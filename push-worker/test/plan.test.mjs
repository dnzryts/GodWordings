// Tests for who gets a push. Run: node --test push-worker/test/
import { test } from "node:test";
import assert from "node:assert/strict";
import { plan, churchTopic, groupTopic } from "../src/plan.js";

const NOW = Date.parse("2026-12-13T10:00:00Z");
const recent = NOW - 60_000;

function fakeStore(docs) {
  return {
    async get(p) { return docs[p] ? { _id: p.split("/").pop(), ...docs[p] } : null; },
    async list(p) {
      return Object.entries(docs)
        .filter(([k]) => k.startsWith(p + "/") && !k.slice(p.length + 1).includes("/"))
        .map(([k, v]) => ({ _id: k.split("/").pop(), ...v }));
    },
  };
}

const base = {
  "churches/c1": { name: "Grace" },
  "churches/c1/members/pastor": { role: "pastor", fcm: ["tok-pastor"] },
  "churches/c1/members/leader": { role: "leader", fcm: ["tok-leader"] },
  "churches/c1/members/anna": { role: "member", fcm: ["tok-anna", "tok-anna2"] },
  "churches/c1/members/ben": { role: "member" },
  "churches/c1/groups/g1": { name: "Youth" },
};

const run = (kind, path, uid, extra) => plan({ kind, path, uid, firestore: fakeStore({ ...base, ...extra }), now: NOW });

test("announcement goes to the church topic with its own title", async () => {
  const r = await run("announcement", "churches/c1/announcements/a1", "pastor",
    { "churches/c1/announcements/a1": { uid: "pastor", title: "Sunday", body: "Service at 9", createdAt: recent } });
  assert.deepEqual(r.topics, [churchTopic("c1")]);
  assert.equal(r.data.kind, "ANNOUNCEMENT");
  assert.equal(r.data.title, "Sunday");
  assert.equal(r.data.church, "Grace");
});

test("someone can't trigger a push for another person's post", async () => {
  await assert.rejects(run("announcement", "churches/c1/announcements/a1", "anna",
    { "churches/c1/announcements/a1": { uid: "pastor", title: "x", body: "y", createdAt: recent } }), /author/);
});

test("old posts are not pushed again", async () => {
  const r = await run("announcement", "churches/c1/announcements/a1", "pastor",
    { "churches/c1/announcements/a1": { uid: "pastor", title: "x", body: "y", createdAt: NOW - 3600_000 } });
  assert.equal(r, null);
});

test("bad paths are refused", async () => {
  await assert.rejects(run("announcement", "users/x", "pastor", {}), /unknown/);
});

test("group message goes to the group topic; encrypted text stays hidden", async () => {
  const r = await run("group", "churches/c1/groups/g1/messages/m1", "anna",
    { "churches/c1/groups/g1/messages/m1": { uid: "anna", name: "Anna", text: "", enc: { k: 1 }, createdAt: recent } });
  assert.deepEqual(r.topics, [groupTopic("c1", "g1")]);
  assert.equal(r.data.title, "Youth");
  assert.equal(r.data.text, "Anna: 🔒");
});

test("pastor-only prayer request reaches only the pastor", async () => {
  const r = await run("request", "churches/c1/requests/r1", "anna",
    { "churches/c1/requests/r1": { uid: "anna", name: "Anna", text: "Pray for my mum", pastorOnly: true, createdAt: recent } });
  assert.deepEqual(r.tokens, ["tok-pastor"]);
});

test("shared prayer request reaches pastor and leaders", async () => {
  const r = await run("request", "churches/c1/requests/r1", "anna",
    { "churches/c1/requests/r1": { uid: "anna", name: "Anna", text: "x", pastorOnly: false, createdAt: recent } });
  assert.deepEqual(r.tokens.sort(), ["tok-leader", "tok-pastor"]);
});

test("pastor's reply reaches the person who asked (all their phones)", async () => {
  const r = await run("reply", "churches/c1/requests/r1/replies/x", "pastor", {
    "churches/c1/requests/r1": { uid: "anna", pastorOnly: true },
    "churches/c1/requests/r1/replies/x": { uid: "pastor", name: "Pastor", text: "Praying", createdAt: recent },
  });
  assert.equal(r.data.kind, "REPLY");
  assert.deepEqual(r.tokens.sort(), ["tok-anna", "tok-anna2"]);
});

test("member's own follow-up reply goes back to the pastor", async () => {
  const r = await run("reply", "churches/c1/requests/r1/replies/x", "anna", {
    "churches/c1/requests/r1": { uid: "anna", pastorOnly: true },
    "churches/c1/requests/r1/replies/x": { uid: "anna", name: "Anna", text: "Thanks", createdAt: recent },
  });
  assert.deepEqual(r.tokens, ["tok-pastor"]);
});

test("private chat: member → pastor, pastor → that member", async () => {
  const toPastor = await run("direct", "churches/c1/threads/anna/messages/m", "anna",
    { "churches/c1/threads/anna/messages/m": { uid: "anna", name: "Anna", text: "Hi", createdAt: recent } });
  assert.deepEqual(toPastor.tokens, ["tok-pastor"]);
  const toAnna = await run("direct", "churches/c1/threads/anna/messages/m", "pastor",
    { "churches/c1/threads/anna/messages/m": { uid: "pastor", name: "Pastor", text: "Hello", createdAt: recent } });
  assert.deepEqual(toAnna.tokens.sort(), ["tok-anna", "tok-anna2"]);
});

test("calls ring urgently: private call to the other person, group call to the group", async () => {
  const p = await run("call", "churches/c1/calls/k1", "pastor",
    { "churches/c1/calls/k1": { startedBy: "pastor", startedByName: "Pastor", startedAt: recent, title: "Prayer", video: true, threadUid: "anna" } });
  assert.equal(p.urgent, true);
  assert.equal(p.data.kind, "CALL");
  assert.equal(p.data.video, "1");
  assert.deepEqual(p.tokens.sort(), ["tok-anna", "tok-anna2"]);
  const g = await run("call", "churches/c1/calls/k2", "leader",
    { "churches/c1/calls/k2": { startedBy: "leader", startedByName: "L", startedAt: recent, title: "Cell", groupId: "g1", threadUid: "" } });
  assert.deepEqual(g.topics, [groupTopic("c1", "g1")]);
});

test("the sender never gets their own push", async () => {
  const r = await run("request", "churches/c1/requests/r1", "pastor",
    { "churches/c1/requests/r1": { uid: "pastor", name: "P", text: "x", pastorOnly: false, createdAt: recent } });
  assert.deepEqual(r.tokens, ["tok-leader"]);
});

test("church settings: only the pastor (owner) can send the quiet update to the church", async () => {
  const docs = { "churches/c1": { name: "Grace", ownerUid: "pastor", settingsAt: recent } };
  const r = await run("settings", "churches/c1", "pastor", docs);
  assert.equal(r.data.kind, "SYNC");
  assert.deepEqual(r.topics, [churchTopic("c1")]);
  await assert.rejects(run("settings", "churches/c1", "anna", docs), /author/);
});

test("prayer chain: public request goes to the whole church; 'I prayed' goes to the person who asked", async () => {
  const wall = await run("request", "churches/c1/requests/r9", "anna",
    { "churches/c1/requests/r9": { uid: "anna", name: "Anna", text: "Exams", public: true, pastorOnly: false, createdAt: recent } });
  assert.equal(wall.data.kind, "PRAYER");
  assert.deepEqual(wall.topics, [churchTopic("c1")]);
  const p = await run("prayed", "churches/c1/requests/r9/prayed/ben", "ben", {
    "churches/c1/requests/r9": { uid: "anna", text: "Exams", public: true },
    "churches/c1/requests/r9/prayed/ben": { uid: "ben", name: "Ben", at: recent },
  });
  assert.equal(p.data.kind, "PRAYED");
  assert.deepEqual(p.tokens.sort(), ["tok-anna", "tok-anna2"]);
});

test("testimonies: new ones go to pastor and leaders; approved ones to the church", async () => {
  const n = await run("testimonyNew", "churches/c1/testimonies/t1", "anna",
    { "churches/c1/testimonies/t1": { uid: "anna", name: "Anna", text: "Healed", approved: false, createdAt: recent } });
  assert.deepEqual(n.tokens.sort(), ["tok-leader", "tok-pastor"]);
  const a = await run("testimony", "churches/c1/testimonies/t1", "pastor",
    { "churches/c1/testimonies/t1": { uid: "anna", name: "Anna", text: "Healed", approved: true, approvedBy: "pastor", approvedAt: recent } });
  assert.deepEqual(a.topics, [churchTopic("c1")]);
  await assert.rejects(run("testimony", "churches/c1/testimonies/t1", "anna",
    { "churches/c1/testimonies/t1": { uid: "anna", approved: true, approvedBy: "pastor", approvedAt: recent } }), /author/);
});

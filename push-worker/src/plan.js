// Decides who gets a push for something just saved, and what it says.
// Kept separate from the Worker so it can be tested with a fake Firestore (see test/plan.test.mjs).

const FRESH_MS = 15 * 60 * 1000;   // only push things saved in the last 15 minutes
const MAX_TEXT = 180;

const PATTERNS = {
  announcement: /^churches\/([^/]+)\/announcements\/([^/]+)$/,
  group:        /^churches\/([^/]+)\/groups\/([^/]+)\/messages\/([^/]+)$/,
  request:      /^churches\/([^/]+)\/requests\/([^/]+)$/,
  reply:        /^churches\/([^/]+)\/requests\/([^/]+)\/replies\/([^/]+)$/,
  direct:       /^churches\/([^/]+)\/threads\/([^/]+)\/messages\/([^/]+)$/,
  call:         /^churches\/([^/]+)\/calls\/([^/]+)$/,
  meeting:      /^churches\/([^/]+)\/meetings\/([^/]+)$/,
  settings:     /^churches\/([^/]+)$/,
  prayed:       /^churches\/([^/]+)\/requests\/([^/]+)\/prayed\/([^/]+)$/,
  testimonyNew: /^churches\/([^/]+)\/testimonies\/([^/]+)$/,
  testimony:    /^churches\/([^/]+)\/testimonies\/([^/]+)$/,
};

export const churchTopic = (cid) => `c_${cid}`;
export const groupTopic = (cid, gid) => `g_${cid}_${gid}`;

function fail(status, message) { const e = new Error(message); e.status = status; return e; }
const short = (s) => { s = String(s || "").trim(); return s.length > MAX_TEXT ? s.slice(0, MAX_TEXT - 1) + "…" : s; };
const shown = (doc) => (doc.enc && !doc.text ? "🔒" : short(doc.text));

/**
 * @param kind      announcement | group | request | reply | direct | call | meeting
 * @param path      the Firestore path the app just wrote
 * @param uid       the sender (from their ID token; Firestore checks the token on every read)
 * @param firestore { get(path), list(path) } reading as the sender
 * @returns {{topics: string[], tokens: string[], data: object, urgent: boolean} | null}
 */
export async function plan({ kind, path, uid, firestore, now }) {
  const re = PATTERNS[kind];
  const m = re && path.match(re);
  if (!m) throw fail(400, "unknown kind or path");
  const cid = m[1];

  // Reading it as the sender proves they may see it (Firestore rules); a missing doc means nothing to send.
  const doc = await firestore.get(path);
  if (!doc) return null;

  const author = kind === "call" ? doc.startedBy : kind === "meeting" ? doc.createdBy : kind === "settings" ? doc.ownerUid
    : kind === "testimony" ? doc.approvedBy : doc.uid;
  if (author !== uid) throw fail(403, "only the author can notify");
  const at = kind === "call" ? doc.startedAt : kind === "settings" ? doc.settingsAt : kind === "prayed" ? doc.at
    : kind === "testimony" ? doc.approvedAt : doc.createdAt;
  if (typeof at !== "number" || Math.abs(now - at) > FRESH_MS) return null;

  const church = (await firestore.get(`churches/${cid}`)) || {};
  let members = null;
  const allMembers = async () => (members ??= await firestore.list(`churches/${cid}/members`));
  const byRole = async (roles) => (await allMembers()).filter((x) => roles.includes(x.role)).map((x) => x._id);
  const tokensOf = async (uids) => {
    const want = new Set(uids.filter((u) => u && u !== uid));
    const out = [];
    for (const x of await allMembers()) if (want.has(x._id)) for (const t of [].concat(x.fcm || [])) if (t) out.push(t);
    return [...new Set(out)];
  };

  const data = {
    kind: "", cid, church: short(church.name), title: "", text: "",
    at: String(Math.floor(at / 1000)), from: uid,
  };
  let topics = [];
  let tokens = [];
  let urgent = false;

  switch (kind) {
    case "announcement":
      Object.assign(data, { kind: "ANNOUNCEMENT", title: short(doc.title), text: short(doc.body) });
      topics = [churchTopic(cid)];
      break;

    case "group": {
      const gid = m[2];
      const g = (await firestore.get(`churches/${cid}/groups/${gid}`)) || {};
      Object.assign(data, { kind: "GROUP", title: short(g.name || church.name), text: `${short(doc.name)}: ${shown(doc)}`, gid });
      topics = [groupTopic(cid, gid)];
      break;
    }

    case "request":
      if (doc.public) {
        // On the prayer wall: the whole church is asked to pray.
        Object.assign(data, { kind: "PRAYER", title: short(doc.name), text: short(doc.text) });
        topics = [churchTopic(cid)];
      } else {
        Object.assign(data, { kind: "REQUEST", title: short(doc.name), text: shown(doc) });
        tokens = await tokensOf(await byRole(doc.pastorOnly ? ["pastor"] : ["pastor", "leader"]));
      }
      break;

    case "prayed": {
      // "Ben prayed for you" to the person who asked.
      const req = (await firestore.get(`churches/${cid}/requests/${m[2]}`)) || {};
      if (m[3] !== uid) throw fail(403, "only the author can notify");
      Object.assign(data, { kind: "PRAYED", title: short(doc.name), text: short(req.text) });
      tokens = await tokensOf([req.uid]);
      break;
    }

    case "testimonyNew":
      // Waiting for approval: tell the pastor and leaders.
      Object.assign(data, { kind: "TESTIMONY_NEW", title: short(doc.name), text: short(doc.text) });
      tokens = await tokensOf(await byRole(["pastor", "leader"]));
      break;

    case "testimony":
      if (!doc.approved) return null;
      Object.assign(data, { kind: "TESTIMONY", title: short(doc.name), text: short(doc.text) });
      topics = [churchTopic(cid)];
      break;

    case "reply": {
      const req = (await firestore.get(`churches/${cid}/requests/${m[2]}`)) || {};
      if (req.uid === uid) {
        Object.assign(data, { kind: "REQUEST", title: short(doc.name), text: shown(doc) });
        tokens = await tokensOf(await byRole(req.pastorOnly ? ["pastor"] : ["pastor", "leader"]));
      } else {
        Object.assign(data, { kind: "REPLY", title: short(church.name), text: shown(doc) });
        tokens = await tokensOf([req.uid]);
      }
      break;
    }

    case "direct": {
      const memberUid = m[2];
      Object.assign(data, { kind: "DIRECT", title: short(doc.name), text: shown(doc) });
      tokens = await tokensOf(uid === memberUid ? await byRole(["pastor"]) : [memberUid]);
      break;
    }

    case "call": {
      urgent = true;
      Object.assign(data, {
        kind: "CALL", title: short(doc.startedByName), text: short(doc.title),
        callId: m[2], video: doc.video ? "1" : "0", gid: doc.groupId || "",
      });
      if (doc.threadUid) tokens = await tokensOf(uid === doc.threadUid ? await byRole(["pastor"]) : [doc.threadUid]);
      else if (doc.groupId) topics = [groupTopic(cid, doc.groupId)];
      else topics = [churchTopic(cid)];
      break;
    }

    case "settings":
      // Church settings changed (service times, verse of the day…): phones fetch them quietly, no notification.
      Object.assign(data, { kind: "SYNC" });
      topics = [churchTopic(cid)];
      break;

    case "meeting":
      Object.assign(data, { kind: "MEETING", title: short(doc.title), text: short(doc.description || church.name), gid: doc.groupId || "" });
      topics = [doc.groupId ? groupTopic(cid, doc.groupId) : churchTopic(cid)];
      break;
  }

  if (!topics.length && !tokens.length) return null;
  return { topics, tokens, data, urgent };
}

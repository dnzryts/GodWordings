import { Navigate, Route, Routes } from 'react-router-dom';
import { allRequests, pendingTestimonies, uid } from '../../lib/church';
import { isLeader } from '../../lib/types';
import { useLoad } from '../../lib/use';
import { ChurchScope, Shell, useChurch } from '../../ui/church';
import { AdminGroups, AdminMeetings, Announcements, Chats, Members, Requests, TestimonyReview } from './Manage';
import Overview from './Overview';
import Settings from './Settings';

/** The church admin dashboard (pastors and leaders). */
export default function AdminApp() {
  return <ChurchScope><Inner /></ChurchScope>;
}

function Inner() {
  const { church, me } = useChurch();
  const reqs = useLoad(() => allRequests(church.id, me.role), [church.id]);
  const pend = useLoad(() => pendingTestimonies(church.id, true), [church.id]);
  if (!isLeader(me.role)) return <Navigate to={`/app/${church.id}`} replace />;
  const base = `/admin/${church.id}`;
  const openReqs = (reqs.data ?? []).filter((r) => r.status === 'open' || (r.lastReplyAt && r.lastReplyFrom === r.uid && r.uid !== uid())).length;
  return (
    <Shell
      switchTo={{ to: `/app/${church.id}`, label: '👤 Member view' }}
      items={[
        { to: base, icon: '🧭', label: 'Overview' },
        { to: `${base}/members`, icon: '👪', label: 'Members', section: 'People' },
        { to: `${base}/groups`, icon: '👥', label: 'Groups' },
        { to: `${base}/announcements`, icon: '📣', label: 'Announcements', section: 'Care & communication' },
        { to: `${base}/requests`, icon: '🙏', label: 'Prayer requests', count: openReqs },
        { to: `${base}/chats`, icon: '💬', label: 'Member chats' },
        { to: `${base}/meetings`, icon: '📅', label: 'Meetings' },
        { to: `${base}/testimonies`, icon: '✨', label: 'Testimonies', count: pend.data?.length },
        { to: `${base}/settings`, icon: '⚙️', label: 'Church settings', section: 'Church' },
      ]}>
      <Routes>
        <Route index element={<Overview />} />
        <Route path="members" element={<Members />} />
        <Route path="groups" element={<AdminGroups />} />
        <Route path="announcements" element={<Announcements />} />
        <Route path="requests" element={<Requests onChange={reqs.reload} />} />
        <Route path="chats" element={<Chats />} />
        <Route path="meetings" element={<AdminMeetings />} />
        <Route path="testimonies" element={<TestimonyReview onChange={pend.reload} />} />
        <Route path="settings" element={<Settings />} />
      </Routes>
    </Shell>
  );
}

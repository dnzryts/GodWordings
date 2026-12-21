import { Route, Routes } from 'react-router-dom';
import { isLeader } from '../../lib/types';
import { BibleReader } from '../../ui/BibleReader';
import { ChurchScope, Shell, useChurch } from '../../ui/church';
import { PageHead } from '../../ui/kit';
import { About, Groups, Meetings, News, PastorChat, Prayer, Testimonies } from './Pages';
import Today from './Today';

/** The members' web app: the church on a computer. */
export default function MemberApp() {
  return <ChurchScope><Inner /></ChurchScope>;
}

function Inner() {
  const { church, me } = useChurch();
  const base = `/app/${church.id}`;
  return (
    <Shell
      switchTo={isLeader(me.role) ? { to: `/admin/${church.id}`, label: '🧭 Open dashboard' } : undefined}
      items={[
        { to: base, icon: '🌅', label: 'Today' },
        { to: `${base}/bible`, icon: '📖', label: 'Bible' },
        { to: `${base}/news`, icon: '📣', label: 'News', section: 'Church' },
        { to: `${base}/prayer`, icon: '🙏', label: 'Prayer' },
        { to: `${base}/testimonies`, icon: '✨', label: 'Testimonies' },
        { to: `${base}/groups`, icon: '👥', label: 'Groups' },
        { to: `${base}/meetings`, icon: '📅', label: 'Meetings' },
        { to: `${base}/pastor`, icon: '💬', label: 'Message the pastor' },
        { to: `${base}/about`, icon: '⛪', label: 'About the church' },
      ]}>
      <Routes>
        <Route index element={<Today />} />
        <Route path="bible" element={<><PageHead title="Holy Bible" sub="English and Tamil — pick a second version to read side by side." /><BibleReader /></>} />
        <Route path="news" element={<News />} />
        <Route path="prayer" element={<Prayer />} />
        <Route path="testimonies" element={<Testimonies />} />
        <Route path="groups" element={<Groups />} />
        <Route path="meetings" element={<Meetings />} />
        <Route path="pastor" element={<PastorChat />} />
        <Route path="about" element={<About />} />
      </Routes>
    </Shell>
  );
}

import { HashRouter, Link, Route, Routes } from 'react-router-dom';
import { SessionProvider } from './lib/session';
import AdminApp from './pages/admin/AdminApp';
import Churches from './pages/Churches';
import Landing from './pages/Landing';
import MemberApp from './pages/member/MemberApp';
import ChurchPage from './pages/public/ChurchPage';
import SignIn from './pages/SignIn';
import { BibleReader } from './ui/BibleReader';
import { Empty } from './ui/kit';

// Hash addresses (#/admin/…) so the site works on any static host without server rules.
export default function App() {
  return (
    <SessionProvider>
      <HashRouter>
        <Routes>
          <Route path="/" element={<Landing />} />
          <Route path="/signin" element={<SignIn />} />
          <Route path="/churches" element={<Churches />} />
          <Route path="/bible" element={<OpenBible />} />
          <Route path="/c/:cid" element={<ChurchPage />} />
          <Route path="/app/:cid/*" element={<MemberApp />} />
          <Route path="/admin/:cid/*" element={<AdminApp />} />
          <Route path="*" element={<div className="section-wrap"><div className="card"><Empty icon="🧭" title="Page not found"><Link to="/">Go home</Link></Empty></div></div>} />
        </Routes>
      </HashRouter>
    </SessionProvider>
  );
}

function OpenBible() {
  return (
    <div className="section-wrap" style={{ maxWidth: 960 }}>
      <div className="row" style={{ marginBottom: 18 }}>
        <Link to="/" className="row" style={{ fontWeight: 800, color: 'var(--ink)' }}><img src="icon.svg" alt="" width={30} />Bible Wordings</Link>
        <div className="grow" /><Link className="btn small" to="/signin">Sign in</Link>
      </div>
      <BibleReader />
    </div>
  );
}

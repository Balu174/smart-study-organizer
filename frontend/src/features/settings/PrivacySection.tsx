import { Link } from 'react-router';
import { ComingLaterBadge } from '@/design-system/components';

export function PrivacySection() {
  return (
    <div className="stack" style={{ maxWidth: 640 }}>
      <h2 className="card-title">Data and privacy</h2>
      <p>
        Read the <Link to="/privacy">privacy notice</Link> you accepted when you signed up. It explains what is stored and
        what is sent to an AI provider (only when one is connected).
      </p>
      <div className="row-between"><span><strong>Download my data</strong><div className="muted text-sm">A file with everything you have created.</div></span><ComingLaterBadge /></div>
      <div className="row-between"><span><strong>Delete my account</strong><div className="muted text-sm">Removes your account, learning data and uploaded files.</div></span><ComingLaterBadge /></div>
    </div>
  );
}

import { Card } from '@/design-system/components';
import { PublicLayout } from './PublicLayout';

/** Plain-language privacy notice shown at sign-up (its version is recorded with the account). */
export default function PrivacyPage() {
  return (
    <PublicLayout>
      <div className="page" style={{ maxWidth: 760 }}>
        <h1>Privacy notice</h1>
        <p className="muted">Version 2026-12-v1 · Plain-language summary</p>
        <Card className="stack">
          <section>
            <h2 className="card-title">Who can use this app</h2>
            <p>This app is for people aged 18 or older. Use by younger students is planned for later, with parental consent.</p>
          </section>
          <section>
            <h2 className="card-title">What we store</h2>
            <p>
              Your email, display name, timezone, the password you chose (stored only as a one-way hash, never readable),
              your study preferences, companion settings, and your learning activity (lessons, practice answers and progress).
              Files you upload are stored on the server that runs this app.
            </p>
          </section>
          <section>
            <h2 className="card-title">AI features</h2>
            <p>
              If the person running this app has connected an AI provider, the text you send to the AI companion or tutor,
              and relevant parts of your study material, are sent to that provider to produce an answer. AI answers are
              always labelled as AI and can be wrong. If no AI provider is connected, nothing is sent anywhere.
            </p>
          </section>
          <section>
            <h2 className="card-title">What we never do</h2>
            <p>We do not sell your data, show advertising, or share your learning record with your college.</p>
          </section>
          <section>
            <h2 className="card-title">Your choices</h2>
            <p>
              You can change your profile and preferences at any time in Settings. In Settings › Data &amp; privacy you can
              "Download my data" (a zip file with everything you have saved) and "Delete my account" (this removes your
              records and uploaded files for good).
            </p>
          </section>
        </Card>
      </div>
    </PublicLayout>
  );
}

import { useSearchParams } from 'react-router';
import { Card, ErrorState, PageSkeleton, Tabs, TabsContent, TabsList, TabsTrigger } from '@/design-system/components';
import { useMe } from '@/lib/auth';
import { usePreferences } from '@/lib/preferences';
import { errorMessage } from '@/lib/api/errors';
import { ProfileSection } from './ProfileSection';
import { StudySection } from './StudySection';
import { AppearanceSection } from './AppearanceSection';
import { CompanionSection } from './CompanionSection';
import { SecuritySection } from './SecuritySection';
import { PrivacySection } from './PrivacySection';
import { ConnectionsSection } from './ConnectionsSection';

const TABS = [
  { id: 'profile', label: 'Profile' },
  { id: 'study', label: 'Learning' },
  { id: 'appearance', label: 'Appearance' },
  { id: 'companion', label: 'Companion' },
  { id: 'security', label: 'Password' },
  { id: 'privacy', label: 'Data & privacy' },
  { id: 'connections', label: 'Connections' },
];

export default function SettingsPage() {
  const [params, setParams] = useSearchParams();
  const tab = TABS.some((t) => t.id === params.get('tab')) ? params.get('tab')! : 'profile';
  const me = useMe();
  const prefs = usePreferences();

  if (me.isPending || prefs.isPending) return <PageSkeleton />;
  if (!me.data || prefs.isError) {
    return <div className="page"><ErrorState message={errorMessage(prefs.error)} onRetry={() => prefs.refetch()} /></div>;
  }

  return (
    <div className="page">
      <header className="page-header"><h1>Settings</h1><p>Everything here can be changed at any time.</p></header>
      <Tabs value={tab} onValueChange={(v) => setParams({ tab: v }, { replace: true })}>
        <TabsList aria-label="Settings sections">
          {TABS.map((t) => <TabsTrigger key={t.id} value={t.id}>{t.label}</TabsTrigger>)}
        </TabsList>
        <Card>
          <TabsContent value="profile"><ProfileSection user={me.data} /></TabsContent>
          {/* key = forces a fresh form when saved preferences change elsewhere */}
          <TabsContent value="study"><StudySection key={JSON.stringify(prefs.data)} prefs={prefs.data} /></TabsContent>
          <TabsContent value="appearance"><AppearanceSection prefs={prefs.data} /></TabsContent>
          <TabsContent value="companion"><CompanionSection /></TabsContent>
          <TabsContent value="security"><SecuritySection /></TabsContent>
          <TabsContent value="privacy"><PrivacySection /></TabsContent>
          <TabsContent value="connections"><ConnectionsSection /></TabsContent>
        </Card>
      </Tabs>
    </div>
  );
}

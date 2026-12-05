import * as RadixTabs from '@radix-ui/react-tabs';
import type { ComponentProps } from 'react';

export const Tabs = RadixTabs.Root;
export function TabsList(props: ComponentProps<typeof RadixTabs.List>) {
  return <RadixTabs.List className="tabs-list" {...props} />;
}
export function TabsTrigger(props: ComponentProps<typeof RadixTabs.Trigger>) {
  return <RadixTabs.Trigger className="tabs-trigger" {...props} />;
}
export const TabsContent = RadixTabs.Content;

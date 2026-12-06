import {
  LayoutDashboard, GraduationCap, Sprout, BookOpen, Network, Library, LineChart, Award, Settings, LifeBuoy, Clock,
  type LucideIcon,
} from 'lucide-react';

export interface NavItem {
  to: string;
  label: string;
  Icon: LucideIcon;
  section?: 'college' | 'skills';
  /** Not built yet: shown greyed out with a "Coming later" badge and is not a link. */
  later?: boolean;
  end?: boolean;
}

export const PRIMARY_NAV: NavItem[] = [
  { to: '/app', label: 'Dashboard', Icon: LayoutDashboard, end: true },
  { to: '/app/college', label: 'College Learning', Icon: GraduationCap, section: 'college' },
  { to: '/app/skills', label: 'My Skills', Icon: Sprout, section: 'skills' },
  { to: '/app/learn', label: 'Learn', Icon: BookOpen },
];

/** Areas that arrive in later build phases. Kept visible (honestly labelled) so the map of the app is clear. */
export const LATER_NAV: NavItem[] = [
  { to: '/app/maps', label: 'Knowledge Maps', Icon: Network, later: true },
  { to: '/app/resources', label: 'Resources', Icon: Library, later: true },
  { to: '/app/progress', label: 'Progress', Icon: LineChart, later: true },
  { to: '/app/achievements', label: 'Achievements', Icon: Award, later: true },
];

export const FOOTER_NAV: NavItem[] = [
  { to: '/app/settings', label: 'Settings', Icon: Settings },
  { to: '/app/help', label: 'Help & status', Icon: LifeBuoy },
  { to: '/app/coming-later', label: 'Coming later', Icon: Clock },
];

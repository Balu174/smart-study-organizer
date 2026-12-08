import {
  LayoutDashboard, GraduationCap, Sprout, BookOpen, Network, Library, LineChart, Award, Settings, LifeBuoy, Clock, ShieldCheck,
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
  { to: '/app/maps', label: 'Knowledge Maps', Icon: Network },
  { to: '/app/progress', label: 'Progress', Icon: LineChart },
  { to: '/app/resources', label: 'Resources', Icon: Library },
  { to: '/app/rewards', label: 'Rewards', Icon: Award },
];

/** Areas that arrive in later build phases (none right now). */
export const LATER_NAV: NavItem[] = [];

/** Only for administrators. */
export const ADMIN_NAV: NavItem[] = [{ to: '/app/admin', label: 'Admin', Icon: ShieldCheck }];

export const FOOTER_NAV: NavItem[] = [
  { to: '/app/settings', label: 'Settings', Icon: Settings },
  { to: '/app/help', label: 'Help & status', Icon: LifeBuoy },
  { to: '/app/coming-later', label: 'Coming later', Icon: Clock },
];

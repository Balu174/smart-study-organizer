import { useEffect, useRef, useState } from 'react';
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router';
import * as Menu from '@radix-ui/react-dropdown-menu';
import { useQuery } from '@tanstack/react-query';
import clsx from 'clsx';
import { GraduationCap, Home, LogOut, LineChart, MessageCircle, MoreHorizontal, Settings, Sprout } from 'lucide-react';
import { useLogout, useMe } from '@/lib/auth';
import { endpoints } from '@/lib/api/endpoints';
import { queryKeys } from '@/lib/queryClient';
import { useAppearance } from '@/lib/theme';
import { Badge, Sheet, ToastRegion, UserInitials } from '@/design-system/components';
import { CompanionPanel } from '@/features/companion/CompanionPanel';
import { useCompanionUi } from '@/features/companion/companionStore';
import { ADMIN_NAV, FOOTER_NAV, LATER_NAV, PRIMARY_NAV, type NavItem } from './nav';
import './shell.css';

function SideLink({ item }: { item: NavItem }) {
  if (item.later) {
    return (
      <span className="nav-link nav-later" aria-disabled="true">
        <span className="row" style={{ gap: 12, flexWrap: 'nowrap' }}>
          <item.Icon aria-hidden="true" />
          <span className="nav-text">{item.label}</span>
        </span>
        <Badge>Later</Badge>
      </span>
    );
  }
  return (
    <NavLink to={item.to} end={item.end} className={({ isActive }) => clsx('nav-link', item.section, isActive && 'active')}
      title={item.label}>
      <item.Icon aria-hidden="true" />
      <span className="nav-text">{item.label}</span>
    </NavLink>
  );
}

function Brand() {
  return (
    <Link to="/app" className="brand">
      <img src="/favicon.svg" alt="" />
      <span className="brand-text">Smart Study</span>
    </Link>
  );
}

/** The frame around every signed-in page: sidebar (desktop), top bar, bottom navigation (mobile). */
/** Destinations already in the mobile bottom bar (not repeated under "More"). */
const BOTTOM_NAV_TO = new Set(['/app', '/app/college', '/app/skills', '/app/progress']);

export function AppShell() {
  const { data: user } = useMe();
  const prefs = useQuery({ queryKey: queryKeys.preferences, queryFn: endpoints.me.preferences });
  useAppearance(prefs.data);
  const logout = useLogout();
  const navigate = useNavigate();
  const location = useLocation();
  const mainRef = useRef<HTMLElement>(null);
  const [moreOpen, setMoreOpen] = useState(false);
  const openCompanion = useCompanionUi((c) => c.setOpen);

  // Move keyboard/screen-reader focus to the new page after navigation.
  useEffect(() => {
    mainRef.current?.focus({ preventScroll: true });
  }, [location.pathname]);

  const signOut = async () => {
    await logout.mutateAsync().catch(() => undefined);
    navigate('/login', { replace: true });
  };

  return (
    <div className="shell">
      <a href="#main" className="skip-link">Skip to content</a>
      <aside className="sidebar" aria-label="Main navigation">
        <Brand />
        <nav className="nav-group" aria-label="Sections">
          {PRIMARY_NAV.map((i) => <SideLink key={i.to} item={i} />)}
        </nav>
        {LATER_NAV.length > 0 && (
          <div className="nav-group" aria-label="Coming later">
            <span className="nav-heading">Coming later</span>
            {LATER_NAV.map((i) => <SideLink key={i.to} item={i} />)}
          </div>
        )}
        <nav className="nav-group sidebar-footer" aria-label="Settings and help">
          <button type="button" className="nav-link" style={{ background: 'none', border: 'none', cursor: 'pointer', width: '100%' }} onClick={() => openCompanion(true)}>
            <MessageCircle aria-hidden="true" /> <span className="nav-text">Companion</span>
          </button>
          {user?.role === 'ADMIN' && ADMIN_NAV.map((i) => <SideLink key={i.to} item={i} />)}
          {FOOTER_NAV.map((i) => <SideLink key={i.to} item={i} />)}
        </nav>
      </aside>

      <div className="main-col">
        <header className="topbar">
          <Brand />
          <nav className="section-switch" aria-label="Switch section">
            <NavLink to="/app/college" className={({ isActive }) => clsx('college', isActive && 'active')}>
              <GraduationCap size={16} aria-hidden="true" /> College
            </NavLink>
            <NavLink to="/app/skills" className={({ isActive }) => clsx('skills', isActive && 'active')}>
              <Sprout size={16} aria-hidden="true" /> Skills
            </NavLink>
          </nav>
          <span className="spacer" />
          <Menu.Root>
            <Menu.Trigger className="profile-trigger">
              <UserInitials name={user?.displayName ?? ''} />
              <span className="visually-hidden">Account menu</span>
            </Menu.Trigger>
            <Menu.Portal>
              <Menu.Content className="menu-content" align="end" sideOffset={6}>
                <div className="menu-label">
                  <strong>{user?.displayName}</strong>
                  <div className="muted">{user?.email}</div>
                </div>
                <div className="menu-sep" />
                <Menu.Item className="menu-item" onSelect={() => navigate('/app/settings')}>
                  <Settings size={16} aria-hidden="true" /> Settings
                </Menu.Item>
                <Menu.Item className="menu-item" onSelect={signOut}>
                  <LogOut size={16} aria-hidden="true" /> Sign out
                </Menu.Item>
              </Menu.Content>
            </Menu.Portal>
          </Menu.Root>
        </header>

        <main id="main" ref={mainRef} tabIndex={-1}>
          <Outlet />
        </main>
      </div>

      <nav className="bottom-nav" aria-label="Main navigation">
        <ul>
          <li><NavLink to="/app" end className={({ isActive }) => clsx(isActive && 'active')}><Home size={22} aria-hidden="true" />Home</NavLink></li>
          <li><NavLink to="/app/college" className={({ isActive }) => clsx('college', isActive && 'active')}><GraduationCap size={22} aria-hidden="true" />College</NavLink></li>
          <li><NavLink to="/app/skills" className={({ isActive }) => clsx('skills', isActive && 'active')}><Sprout size={22} aria-hidden="true" />Skills</NavLink></li>
          <li><NavLink to="/app/progress" className={({ isActive }) => clsx(isActive && 'active')}><LineChart size={22} aria-hidden="true" />Progress</NavLink></li>
          <li><button type="button" onClick={() => openCompanion(true)} aria-haspopup="dialog"><MessageCircle size={22} aria-hidden="true" />Companion</button></li>
          <li><button type="button" onClick={() => setMoreOpen(true)} aria-haspopup="dialog"><MoreHorizontal size={22} aria-hidden="true" />More</button></li>
        </ul>
      </nav>
      <Sheet open={moreOpen} onOpenChange={setMoreOpen} title="More">
        {/* Choosing any entry closes the sheet. */}
        <ul className="more-list" onClick={(e) => (e.target as HTMLElement).closest('a') && setMoreOpen(false)}>
          {[...PRIMARY_NAV.filter((i) => !BOTTOM_NAV_TO.has(i.to)), ...LATER_NAV, ...(user?.role === 'ADMIN' ? ADMIN_NAV : []), ...FOOTER_NAV].map((i) => (
            <li key={i.to}><SideLink item={i} /></li>
          ))}
          <li>
            <button type="button" className="nav-link" style={{ width: '100%', background: 'none', border: 'none', cursor: 'pointer' }} onClick={signOut}>
              <LogOut aria-hidden="true" /> <span className="nav-text">Sign out</span>
            </button>
          </li>
        </ul>
      </Sheet>
      <CompanionPanel />
      <ToastRegion />
    </div>
  );
}

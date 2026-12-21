/**
 * App Shell component/module.
 * Props are declared by the component types in this module.
 * API integration: no direct HTTP calls are made in this module.
 */
 import React, { useState } from 'react';
 import { Badge, Logo, NavItem } from '../ui';
 import { useAuth } from '../../context/useAuth';
 import { BranchSelector } from '../../features/auth/components/BranchSelector';

interface NavMenu {
  id: string;
  label: string;
  icon?: React.ReactNode;
  path: string;
}

interface AppShellProps {
  menus: NavMenu[];
  activePath: string;
  onNavigate: (path: string) => void;
  onSignOut: () => void;
  children: React.ReactNode;
}

export const AppShell: React.FC<AppShellProps> = ({ menus, activePath, onNavigate, onSignOut, children }) => {
  const [mobileOpen, setMobileOpen] = useState(false);
  const { user } = useAuth();

  const handleNav = (path: string) => {
    if (path === '/logout') {
      onSignOut();
      setMobileOpen(false);
      return;
    }
    onNavigate(path);
    setMobileOpen(false);
  };

  return (
    <div className="min-h-screen flex bg-canvas text-text">
      <aside className="hidden md:flex flex-col w-[232px] shrink-0 bg-sidebar p-4 border-r border-border">
        <div className="py-2 mb-6">
          <Logo />
        </div>
        <nav className="flex flex-col gap-1.5 flex-1">
          {menus.map((item) => (
            <NavItem
              key={item.id}
              icon={item.icon}
              label={item.label}
              active={activePath === item.path}
              onClick={() => handleNav(item.path)}
            />
          ))}
        </nav>
        {user && (
          <div className="mt-5 border-t border-white/15 px-2 pt-4">
            <p className="truncate text-sm font-semibold text-white" title={user.fullName}>{user.fullName}</p>
            <div className="mt-2"><Badge status="neutral" label={user.role} /></div>
          </div>
        )}
      </aside>

      {mobileOpen && (
        <div className="fixed inset-0 z-50 md:hidden flex">
          <div className="fixed inset-0 bg-sidebar/60" onClick={() => setMobileOpen(false)} />
          <aside role="dialog" className="relative w-[232px] max-w-[80vw] bg-sidebar p-4 flex flex-col z-10">
            <div className="flex items-center justify-between py-2 mb-6">
              <Logo />
              <button onClick={() => setMobileOpen(false)} className="text-white p-1.5">
                ✕
              </button>
            </div>
            <nav className="flex flex-col gap-1.5">
              {menus.map((item) => (
                <NavItem
                  key={item.id}
                  icon={item.icon}
                  label={item.label}
                  active={activePath === item.path}
                  onClick={() => handleNav(item.path)}
                />
              ))}
            </nav>
          </aside>
        </div>
      )}

      <div className="flex-1 flex flex-col min-w-0">
        <header className="md:hidden h-14 bg-sidebar px-4 flex items-center justify-between">
          <Logo />
          <div className="flex items-center gap-3">
            {user && (
              <div className="max-w-[150px] text-right">
                <p className="truncate text-xs font-semibold text-white">{user.fullName}</p>
                <p className="text-[10px] uppercase tracking-wide text-white/65">{user.role}</p>
              </div>
            )}
            <button onClick={() => setMobileOpen(true)} className="text-white p-2" aria-label="Open navigation">
              ☰
            </button>
          </div>
        </header>
        <main className="flex-1 p-6 md:p-8 max-w-7xl w-full mx-auto">
          <div className="has-[label]:mb-5"><BranchSelector /></div>
          {children}
        </main>
      </div>
    </div>
  );
};

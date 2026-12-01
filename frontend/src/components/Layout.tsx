import { Suspense } from 'react';
import { Link, NavLink, Outlet, useNavigate } from 'react-router';
import { useAuth } from '../auth/useAuth';
import { ThemeToggle } from './ThemeToggle';

export function Layout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  const onLogout = () => {
    logout();
    navigate('/login', { replace: true });
  };

  return (
    <div className="shell">
      <header className="topbar">
        <Link to="/" className="brand">
          Ledgerly
        </Link>
        {user && (
          <nav aria-label="Main">
            <NavLink to="/" end>
              Dashboard
            </NavLink>
            <NavLink to="/invoices">Invoices</NavLink>
            <NavLink to="/expenses">Expenses</NavLink>
            <NavLink to="/clients">Clients</NavLink>
            <NavLink to="/agents">Agents</NavLink>
          </nav>
        )}
        <div className="spacer" />
        <ThemeToggle />
        {user ? (
          <>
            <span className="muted business-name">{user.businessName}</span>
            <button type="button" className="secondary" onClick={onLogout}>
              Log out
            </button>
          </>
        ) : (
          <NavLink to="/login">Log in</NavLink>
        )}
      </header>
      <main className="app">
        <Suspense fallback={<p role="status">Loading…</p>}>
          <Outlet />
        </Suspense>
      </main>
    </div>
  );
}

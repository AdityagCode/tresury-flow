import { Navigate, Outlet, useLocation } from 'react-router-dom';
import type { Role } from '../api/types';
import { FullPageSpinner } from '../components/Spinner';
import { useAuth } from './AuthContext';
import { HOME_BY_ROLE } from './roles';

/**
 * Hides pages from users who may not use them. This is for a sensible interface only:
 * the backend checks every request itself.
 */
export function ProtectedRoute({ allowedRoles }: { allowedRoles?: Role[] }) {
  const { status, user } = useAuth();
  const location = useLocation();

  if (status === 'restoring') {
    return <FullPageSpinner />;
  }
  if (!user) {
    return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  }
  if (allowedRoles && !allowedRoles.includes(user.role)) {
    return <Navigate to={HOME_BY_ROLE[user.role]} replace />;
  }
  return <Outlet />;
}

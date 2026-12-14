import { Navigate, Route, Routes } from 'react-router-dom';
import { useAuth } from './auth/AuthContext';
import { ProtectedRoute } from './auth/ProtectedRoute';
import { HOME_BY_ROLE, ROLES_SEEING_DASHBOARD, ROLES_SEEING_REPORTS } from './auth/roles';
import { FullPageSpinner } from './components/Spinner';
import { AppLayout } from './layouts/AppLayout';
import { AuditLog } from './pages/AuditLog';
import { Dashboard } from './pages/Dashboard';
import { Login } from './pages/Login';
import { RiskRules } from './pages/admin/RiskRules';
import { Users } from './pages/admin/Users';
import { PaymentDetail } from './pages/payments/PaymentDetail';
import { PaymentForm } from './pages/payments/PaymentForm';
import { PaymentList } from './pages/payments/PaymentList';
import { Transactions } from './pages/Transactions';

export function App() {
  return (
    <Routes>
      <Route path="/login" element={<Login />} />
      <Route element={<ProtectedRoute />}>
        <Route element={<AppLayout />}>
          <Route index element={<Home />} />
          <Route path="/payments" element={<PaymentList title="Payments" subtitle="Every payment you can see, newest first." />} />
          <Route path="/payments/:id" element={<PaymentDetail />} />
          <Route element={<ProtectedRoute allowedRoles={['EMPLOYEE']} />}>
            <Route path="/payments/new" element={<PaymentForm />} />
          </Route>
          <Route element={<ProtectedRoute allowedRoles={['FINANCE_MANAGER']} />}>
            <Route
              path="/review"
              element={<PaymentList title="Review queue" subtitle="New requests, oldest first. Check the risk results, then forward or reject." fixedStatus="PENDING_REVIEW" emptyMessage="Nothing waiting for review." />}
            />
          </Route>
          <Route element={<ProtectedRoute allowedRoles={['APPROVER']} />}>
            <Route
              path="/approvals"
              element={<PaymentList title="Approval queue" subtitle="Reviewed requests waiting for a decision, oldest first." fixedStatus="PENDING_APPROVAL" emptyMessage="Nothing waiting for approval." />}
            />
          </Route>
          <Route element={<ProtectedRoute allowedRoles={ROLES_SEEING_DASHBOARD} />}>
            <Route path="/dashboard" element={<Dashboard />} />
          </Route>
          <Route element={<ProtectedRoute allowedRoles={ROLES_SEEING_REPORTS} />}>
            <Route path="/transactions" element={<Transactions />} />
            <Route path="/audit-log" element={<AuditLog />} />
          </Route>
          <Route element={<ProtectedRoute allowedRoles={['ADMIN']} />}>
            <Route path="/admin/risk-rules" element={<RiskRules />} />
            <Route path="/admin/users" element={<Users />} />
          </Route>
          <Route path="*" element={<Home />} />
        </Route>
      </Route>
    </Routes>
  );
}

/** Sends each role to its own starting page. */
function Home() {
  const { user } = useAuth();
  return user ? <Navigate to={HOME_BY_ROLE[user.role]} replace /> : <FullPageSpinner />;
}

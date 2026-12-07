import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider, getHomePathForUser, useAuth } from './contexts/AuthContext';
import { ToastProvider } from './contexts/ToastContext';
import { PortalLayout } from './layouts/PortalLayout';
import { ProtectedRoute } from './routes/ProtectedRoute';

import { LoginPage } from './pages/auth/LoginPage';
import { ProfilePage } from './pages/shared/ProfilePage';
import { ComplaintDetailPage } from './pages/shared/ComplaintDetailPage';

import { AdminDashboardPage } from './pages/admin/AdminDashboardPage';
import { UsersPage } from './pages/admin/UsersPage';
import { FloorsPage } from './pages/admin/FloorsPage';
import { ApartmentsPage } from './pages/admin/ApartmentsPage';
import { ResidentsPage } from './pages/admin/ResidentsPage';
import { VehiclesPage } from './pages/admin/VehiclesPage';
import { TechniciansPage } from './pages/admin/TechniciansPage';
import { ComplaintsListPage } from './pages/admin/ComplaintsListPage';
import { AnnouncementsPage } from './pages/admin/AnnouncementsPage';
import { SettingsLogsPage } from './pages/admin/SettingsLogsPage';

import { AccountantDashboardPage } from './pages/accountant/AccountantDashboardPage';
import { FeesPage } from './pages/accountant/FeesPage';
import { InvoicesPage } from './pages/accountant/InvoicesPage';
import { PaymentsPage } from './pages/accountant/PaymentsPage';
import { ReportsPage } from './pages/accountant/ReportsPage';

import { TechnicianDashboardPage } from './pages/technician/TechnicianDashboardPage';
import { TechnicianTasksPage } from './pages/technician/TechnicianTasksPage';

import { ResidentDashboardPage } from './pages/resident/ResidentDashboardPage';
import { ResidentApartmentPage } from './pages/resident/ResidentApartmentPage';
import { CreateComplaintPage } from './pages/resident/CreateComplaintPage';
import { ResidentNotificationsPage } from './pages/resident/ResidentNotificationsPage';

function RootRedirect() {
  const { user, loading, isAuthenticated } = useAuth();
  if (loading) return null;
  if (!isAuthenticated) return <Navigate to="/login" replace />;
  return <Navigate to={getHomePathForUser(user)} replace />;
}

export default function App() {
  return (
    <BrowserRouter>
      <ToastProvider>
        <AuthProvider>
          <Routes>
            <Route path="/login" element={<LoginPage />} />
            <Route path="/" element={<RootRedirect />} />

            {/* ADMIN & MANAGER */}
            <Route element={<ProtectedRoute allowedRoles={['ADMIN', 'MANAGER']} />}>
              <Route element={<PortalLayout />}>
                <Route path="/admin/dashboard" element={<AdminDashboardPage />} />
                <Route path="/admin/floors" element={<FloorsPage />} />
                <Route path="/admin/apartments" element={<ApartmentsPage />} />
                <Route path="/admin/residents" element={<ResidentsPage />} />
                <Route path="/admin/vehicles" element={<VehiclesPage />} />
                <Route path="/admin/complaints" element={<ComplaintsListPage />} />
                <Route path="/admin/complaints/:id" element={<ComplaintDetailPage />} />
                <Route path="/admin/technicians" element={<TechniciansPage />} />
                <Route path="/admin/fees" element={<FeesPage />} />
                <Route path="/admin/invoices" element={<InvoicesPage />} />
                <Route path="/admin/payments" element={<PaymentsPage />} />
                <Route path="/admin/announcements" element={<AnnouncementsPage />} />
                <Route path="/admin/reports" element={<ReportsPage />} />
                <Route path="/admin/profile" element={<ProfilePage />} />
              </Route>
            </Route>

            {/* ADMIN ONLY */}
            <Route element={<ProtectedRoute allowedRoles={['ADMIN']} />}>
              <Route element={<PortalLayout />}>
                <Route path="/admin/users" element={<UsersPage />} />
                <Route path="/admin/settings" element={<SettingsLogsPage />} />
              </Route>
            </Route>

            {/* ACCOUNTANT */}
            <Route element={<ProtectedRoute allowedRoles={['ACCOUNTANT', 'ADMIN']} />}>
              <Route element={<PortalLayout />}>
                <Route path="/accountant/dashboard" element={<AccountantDashboardPage />} />
                <Route path="/accountant/fees" element={<FeesPage />} />
                <Route path="/accountant/invoices" element={<InvoicesPage />} />
                <Route path="/accountant/payments" element={<PaymentsPage />} />
                <Route path="/accountant/reports" element={<ReportsPage />} />
                <Route path="/accountant/profile" element={<ProfilePage />} />
              </Route>
            </Route>

            {/* TECHNICIAN */}
            <Route element={<ProtectedRoute allowedRoles={['TECHNICIAN']} />}>
              <Route element={<PortalLayout />}>
                <Route path="/technician/dashboard" element={<TechnicianDashboardPage />} />
                <Route path="/technician/tasks" element={<TechnicianTasksPage />} />
                <Route path="/technician/tasks/:id" element={<ComplaintDetailPage />} />
                <Route path="/technician/profile" element={<ProfilePage />} />
              </Route>
            </Route>

            {/* RESIDENT */}
            <Route element={<ProtectedRoute allowedRoles={['RESIDENT']} />}>
              <Route element={<PortalLayout />}>
                <Route path="/resident/dashboard" element={<ResidentDashboardPage />} />
                <Route path="/resident/apartment" element={<ResidentApartmentPage />} />
                <Route path="/resident/vehicles" element={<VehiclesPage residentMode />} />
                <Route path="/resident/invoices" element={<InvoicesPage residentMode />} />
                <Route path="/resident/complaints" element={<ComplaintsListPage residentMode />} />
                <Route path="/resident/complaints/create" element={<CreateComplaintPage />} />
                <Route path="/resident/complaints/:id" element={<ComplaintDetailPage />} />
                <Route path="/resident/notifications" element={<ResidentNotificationsPage />} />
                <Route path="/resident/profile" element={<ProfilePage />} />
              </Route>
            </Route>

            <Route path="*" element={<RootRedirect />} />
          </Routes>
        </AuthProvider>
      </ToastProvider>
    </BrowserRouter>
  );
}

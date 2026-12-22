import { useEffect } from "react";
import { BrowserRouter, Navigate, Route, Routes, useNavigate } from "react-router-dom";
import { RefreshCw, WifiOff } from "lucide-react";
import {
  AuthProvider,
  getHomePathForUser,
  useAuth,
} from "./contexts/auth-context";
import { ToastProvider } from "./contexts/toast-context";
import { PortalLayout } from "./layouts/portal-layout";
import { ProtectedRoute } from "./routes/protected-route";
import { PublicOnlyRoute } from "./routes/public-only-route";
import { Button, LoadingState } from "./components/ui";

import { LoginPage } from "./pages/auth/login-page";
import { RegisterPage } from "./pages/auth/register-page";
import { ForgotPasswordPage } from "./pages/auth/forgot-password-page";
import { ResetPasswordPage } from "./pages/auth/reset-password-page";
import { ProfilePage } from "./pages/shared/profile-page";
import { ComplaintDetailPage } from "./pages/shared/complaint-detail-page";
import { DocumentsPage } from "./pages/shared/documents-page";
import { HomeHubAiAssistantPage } from "./pages/shared/homehub-ai-assistant-page";

import { AdminDashboardPage } from "./pages/admin/admin-dashboard-page";
import { UsersPage } from "./pages/admin/users-page";
import { FloorsPage } from "./pages/admin/floors-page";
import { ApartmentsPage } from "./pages/admin/apartments-page";
import { ResidentsPage } from "./pages/admin/residents-page";
import { ResidencyRequestsPage } from "./pages/admin/residency-requests-page";
import { ContractsPage } from "./pages/admin/contracts-page";
import { VehiclesPage } from "./pages/admin/vehicles-page";
import { TechniciansPage } from "./pages/admin/technicians-page";
import { MaintenancePage } from "./pages/admin/maintenance-page";
import { ComplaintsListPage } from "./pages/admin/complaints-list-page";
import { AnnouncementsPage } from "./pages/admin/announcements-page";
import { SettingsLogsPage } from "./pages/admin/settings-logs-page";
import { GoogleSheetsPage } from "./pages/admin/google-sheets-page";

import { AccountantDashboardPage } from "./pages/accountant/accountant-dashboard-page";
import { FeesPage } from "./pages/accountant/fees-page";
import { UtilityReadingsPage } from "./pages/accountant/utility-readings-page";
import { InvoicesPage } from "./pages/accountant/invoices-page";
import { PaymentsPage } from "./pages/accountant/payments-page";
import { ReportsPage } from "./pages/accountant/reports-page";

import { TechnicianDashboardPage } from "./pages/technician/technician-dashboard-page";
import { TechnicianTasksPage } from "./pages/technician/technician-tasks-page";
import { TechnicianUtilityPage } from "./pages/technician/technician-utility-page";

import { ResidentDashboardPage } from "./pages/resident/resident-dashboard-page";
import { ResidentApartmentPage } from "./pages/resident/resident-apartment-page";
import { ResidentUtilityPage } from "./pages/resident/resident-utility-page";
import { CreateComplaintPage } from "./pages/resident/create-complaint-page";
import { AiComplaintAssistantPage } from "./pages/resident/ai-complaint-assistant-page";
import { ResidentNotificationsPage } from "./pages/resident/resident-notifications-page";

import { HvacDashboardPage } from "./pages/hvac/HvacDashboardPage";
import { HvacEquipmentListPage } from "./pages/hvac/HvacEquipmentListPage";
import { HvacEquipmentDetailPage } from "./pages/hvac/HvacEquipmentDetailPage";
import { HvacMonitoringPage } from "./pages/hvac/HvacMonitoringPage";
import { HvacAiOptimizationPage } from "./pages/hvac/HvacAiOptimizationPage";
import { HvacSchedulePage } from "./pages/hvac/HvacSchedulePage";
import { HvacMaintenancePage } from "./pages/hvac/HvacMaintenancePage";

function DeepLinkListener() {
  const navigate = useNavigate();

  useEffect(() => {
    const onDeepLink = (event) => {
      const targetPath = event?.detail?.path;
      if (targetPath && typeof targetPath === "string" && targetPath.startsWith("/")) {
        navigate(targetPath);
      }
    };
    window.addEventListener("homehub:deep-link", onDeepLink);
    return () => window.removeEventListener("homehub:deep-link", onDeepLink);
  }, [navigate]);

  return null;
}

function RootRedirect() {
  const {
    user,
    loading,
    isAuthenticated,
    sessionBootstrapError,
    retryBootstrapSession,
    clearSession,
  } = useAuth();
  if (loading) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-ocean-surface">
        <LoadingState message="Đang tải hệ thống..." />
      </div>
    );
  }
  if (!isAuthenticated && sessionBootstrapError) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-ocean-surface p-4">
        <div className="w-full max-w-md rounded-2xl border border-ocean-border/20 bg-white p-6 text-center shadow-lg space-y-4">
          <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-full bg-amber-50 text-amber-600">
            <WifiOff className="h-6 w-6" />
          </div>
          <div className="space-y-1.5">
            <h2 className="text-base font-semibold text-ocean-text">
              Không thể kết nối máy chủ
            </h2>
            <p className="text-sm text-ocean-text/70">{sessionBootstrapError}</p>
          </div>
          <div className="flex flex-wrap items-center justify-center gap-2.5 pt-1">
            <Button onClick={retryBootstrapSession}>
              <RefreshCw className="h-4 w-4" /> Thử kết nối lại
            </Button>
            <Button variant="secondary" onClick={clearSession}>
              Đăng nhập lại
            </Button>
          </div>
        </div>
      </div>
    );
  }
  if (!isAuthenticated) return <Navigate to="/login" replace />;
  return <Navigate to={getHomePathForUser(user)} replace />;
}

export default function App() {
  return (
    <BrowserRouter>
      <DeepLinkListener />
      <ToastProvider>
        <AuthProvider>
          <Routes>
            <Route element={<PublicOnlyRoute />}>
              <Route path="/login" element={<LoginPage />} />
              <Route path="/register" element={<RegisterPage />} />
              <Route path="/forgot-password" element={<ForgotPasswordPage />} />
            </Route>
            <Route path="/reset-password" element={<ResetPasswordPage />} />
            <Route path="/" element={<RootRedirect />} />

            {/* ADMIN & MANAGER */}
            <Route
              element={<ProtectedRoute allowedRoles={["ADMIN", "MANAGER"]} />}
            >
              <Route element={<PortalLayout />}>
                <Route
                  path="/admin/dashboard"
                  element={<AdminDashboardPage />}
                />
                <Route path="/admin/floors" element={<FloorsPage />} />
                <Route path="/admin/apartments" element={<ApartmentsPage />} />
                <Route path="/admin/residents" element={<ResidentsPage />} />
                <Route
                  path="/admin/residency-requests"
                  element={<ResidencyRequestsPage />}
                />
                <Route path="/admin/vehicles" element={<VehiclesPage />} />
                <Route
                  path="/admin/complaints"
                  element={<ComplaintsListPage />}
                />
                <Route
                  path="/admin/complaints/:id"
                  element={<ComplaintDetailPage />}
                />
                <Route
                  path="/admin/technicians"
                  element={<TechniciansPage />}
                />
                <Route
                  path="/admin/maintenance"
                  element={<MaintenancePage />}
                />
                <Route path="/admin/fees" element={<FeesPage />} />
                <Route path="/admin/utility-readings" element={<UtilityReadingsPage />} />
                <Route path="/admin/invoices" element={<InvoicesPage />} />
                <Route path="/admin/contracts" element={<ContractsPage />} />
                <Route path="/admin/payments" element={<PaymentsPage />} />
                <Route path="/admin/integrations/google-sheets" element={<GoogleSheetsPage />} />
                <Route
                  path="/admin/announcements"
                  element={<AnnouncementsPage />}
                />
                <Route path="/admin/documents" element={<DocumentsPage />} />
                <Route
                  path="/admin/notifications"
                  element={<ResidentNotificationsPage />}
                />
                <Route path="/admin/reports" element={<ReportsPage />} />
                <Route path="/admin/ai-assistant" element={<HomeHubAiAssistantPage />} />
                <Route path="/admin/hvac/dashboard" element={<HvacDashboardPage />} />
                <Route path="/admin/hvac/equipment" element={<HvacEquipmentListPage />} />
                <Route path="/admin/hvac/equipment/:id" element={<HvacEquipmentDetailPage />} />
                <Route path="/admin/hvac/monitoring" element={<HvacMonitoringPage />} />
                <Route path="/admin/hvac/ai" element={<HvacAiOptimizationPage />} />
                <Route path="/admin/hvac/schedules" element={<HvacSchedulePage />} />
                <Route path="/admin/hvac/maintenance" element={<HvacMaintenancePage />} />
                <Route path="/admin/profile" element={<ProfilePage />} />
              </Route>
            </Route>

            {/* ADMIN ONLY */}
            <Route element={<ProtectedRoute allowedRoles={["ADMIN"]} />}>
              <Route element={<PortalLayout />}>
                <Route path="/admin/users" element={<UsersPage />} />
                <Route path="/admin/settings" element={<SettingsLogsPage />} />
              </Route>
            </Route>

            {/* ACCOUNTANT */}
            <Route
              element={
                <ProtectedRoute allowedRoles={["ACCOUNTANT", "ADMIN"]} />
              }
            >
              <Route element={<PortalLayout />}>
                <Route
                  path="/accountant/dashboard"
                  element={<AccountantDashboardPage />}
                />
                <Route path="/accountant/fees" element={<FeesPage />} />
                <Route path="/accountant/utility-readings" element={<UtilityReadingsPage />} />
                <Route path="/accountant/invoices" element={<InvoicesPage />} />
                <Route path="/accountant/payments" element={<PaymentsPage />} />
                <Route path="/accountant/reports" element={<ReportsPage />} />
                <Route path="/accountant/integrations/google-sheets" element={<GoogleSheetsPage />} />
                <Route path="/accountant/ai-assistant" element={<HomeHubAiAssistantPage />} />
                <Route path="/accountant/hvac/maintenance" element={<HvacMaintenancePage />} />
                <Route
                  path="/accountant/notifications"
                  element={<ResidentNotificationsPage />}
                />
                <Route path="/accountant/profile" element={<ProfilePage />} />
              </Route>
            </Route>

            {/* TECHNICIAN */}
            <Route element={<ProtectedRoute allowedRoles={["TECHNICIAN"]} />}>
              <Route element={<PortalLayout />}>
                <Route
                  path="/technician/dashboard"
                  element={<TechnicianDashboardPage />}
                />
                <Route
                  path="/technician/tasks"
                  element={<TechnicianTasksPage />}
                />
                <Route
                  path="/technician/tasks/:id"
                  element={<ComplaintDetailPage />}
                />
                <Route
                  path="/technician/maintenance"
                  element={<MaintenancePage />}
                />
                <Route
                  path="/technician/utility-readings"
                  element={<TechnicianUtilityPage />}
                />
                <Route
                  path="/technician/integrations/google-sheets"
                  element={<GoogleSheetsPage />}
                />
                <Route path="/technician/ai-assistant" element={<HomeHubAiAssistantPage />} />
                <Route path="/technician/hvac/equipment" element={<HvacEquipmentListPage />} />
                <Route path="/technician/hvac/equipment/:id" element={<HvacEquipmentDetailPage />} />
                <Route path="/technician/hvac/monitoring" element={<HvacMonitoringPage />} />
                <Route path="/technician/hvac/maintenance" element={<HvacMaintenancePage />} />
                <Route
                  path="/technician/notifications"
                  element={<ResidentNotificationsPage />}
                />
                <Route path="/technician/profile" element={<ProfilePage />} />
              </Route>
            </Route>

            {/* RESIDENT */}
            <Route element={<ProtectedRoute allowedRoles={["RESIDENT"]} />}>
              <Route element={<PortalLayout />}>
                <Route
                  path="/resident/dashboard"
                  element={<ResidentDashboardPage />}
                />
                <Route
                  path="/resident/apartment"
                  element={<ResidentApartmentPage />}
                />
                <Route
                  path="/resident/contracts"
                  element={<ContractsPage residentMode />}
                />
                <Route
                  path="/resident/vehicles"
                  element={<VehiclesPage residentMode />}
                />
                <Route
                  path="/resident/invoices"
                  element={<InvoicesPage residentMode />}
                />
                <Route
                  path="/resident/utility-readings"
                  element={<ResidentUtilityPage />}
                />
                <Route
                  path="/resident/complaints"
                  element={<ComplaintsListPage residentMode />}
                />
                <Route
                  path="/resident/complaints/create"
                  element={<CreateComplaintPage />}
                />
                <Route
                  path="/resident/complaints/ai-assistant"
                  element={<AiComplaintAssistantPage />}
                />
                <Route
                  path="/resident/complaints/:id"
                  element={<ComplaintDetailPage />}
                />
                <Route path="/resident/documents" element={<DocumentsPage />} />
                <Route path="/resident/ai-assistant" element={<HomeHubAiAssistantPage />} />
                <Route
                  path="/resident/notifications"
                  element={<ResidentNotificationsPage />}
                />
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

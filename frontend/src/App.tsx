import { BrowserRouter, Route, Routes } from 'react-router-dom'
import AppLayout from '@/components/layout/AppLayout'
import { ToastProvider } from '@/components/ui/toast'
import { AuthProvider } from '@/features/auth/AuthContext'
import ProtectedRoute from '@/features/auth/ProtectedRoute'
import CalendarPage from '@/pages/CalendarPage'
import CareerDevelopmentPage from '@/pages/CareerDevelopmentPage'
import CareerReportsPage from '@/pages/CareerReportsPage'
import ContactDetailPage from '@/pages/ContactDetailPage'
import DashboardPage from '@/pages/DashboardPage'
import InsightsPage from '@/pages/InsightsPage'
import JobDetailPage from '@/pages/JobDetailPage'
import JobManagementPage from '@/pages/JobManagementPage'
import LoginPage from '@/pages/LoginPage'
import RegisterPage from '@/pages/RegisterPage'
import NetworkHubPage from '@/pages/NetworkHubPage'
import ProfilePage from '@/pages/ProfilePage'
import SettingsPage from '@/pages/SettingsPage'

export default function App() {
  return (
    <ToastProvider>
      <AuthProvider>
        <BrowserRouter>
          <Routes>
            <Route path="/login" element={<LoginPage />} />
            <Route path="/register" element={<RegisterPage />} />
            <Route
              path="/"
              element={
                <ProtectedRoute>
                  <AppLayout />
                </ProtectedRoute>
              }
            >
              <Route index element={<DashboardPage />} />
              <Route path="profile" element={<ProfilePage />} />
              <Route path="jobs" element={<JobManagementPage />} />
              <Route path="jobs/:jobId" element={<JobDetailPage />} />
              <Route path="network" element={<NetworkHubPage />} />
              <Route path="network/:contactId" element={<ContactDetailPage />} />
              <Route path="development" element={<CareerDevelopmentPage />} />
              <Route path="calendar" element={<CalendarPage />} />
              <Route path="insights" element={<InsightsPage />} />
              <Route path="reports" element={<CareerReportsPage />} />
              <Route path="settings" element={<SettingsPage />} />
            </Route>
          </Routes>
        </BrowserRouter>
      </AuthProvider>
    </ToastProvider>
  )
}

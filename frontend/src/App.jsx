import { BrowserRouter, Link, Route, Routes } from 'react-router-dom'
import { AuthProvider } from './auth/AuthContext'
import { LoginPage } from './auth/AuthPages'
import FirstPasswordPage from './auth/FirstPasswordPage'
import { FIRST_PASSWORD_PATH, GuestOnly, RequireAdmin, RequireAuth, RequirePermission, useHome } from './auth/Guards'
import ProfilePage from './auth/ProfilePage'
import CompanyPage from './company/CompanyPage'
import ContractListPage from './contract/ContractListPage'
import ContractPrintPage from './contract/ContractPrintPage'
import HolidayPage from './attendance/HolidayPage'
import MyAttendancePage from './attendance/MyAttendancePage'
import ShiftPage from './attendance/ShiftPage'
import TimesheetPage from './attendance/TimesheetPage'
import AdminLayout from './components/AdminLayout'
import ErrorBoundary from './components/ErrorBoundary'
import { FullPageMessage } from './components/States'
import { ToastProvider } from './components/Toast'
import UserLayout from './components/UserLayout'
import DashboardPage from './dashboard/DashboardPage'
import DecisionListPage from './decision/DecisionListPage'
import PayrollDetailPage from './payroll/PayrollDetailPage'
import PayrollListPage from './payroll/PayrollListPage'
import RewardPage from './reward/RewardPage'
import ReportsPage from './report/ReportsPage'
import AnnouncementPage from './announcement/AnnouncementPage'
import AssetPage from './asset/AssetPage'
import MyAnnouncementsPage from './announcement/MyAnnouncementsPage'
import AnnouncementDetailPage from './announcement/AnnouncementDetailPage'
import MyPayslipsPage from './payroll/MyPayslipsPage'
import DepartmentPage from './department/DepartmentPage'
import EmployeeListPage from './employee/EmployeeListPage'
import EmployeeProfilePage from './employee/EmployeeProfilePage'
import LeaveBalancePage from './leave/LeaveBalancePage'
import LeaveReviewPage from './leave/LeaveReviewPage'
import MyLeavesPage from './leave/MyLeavesPage'
import PermissionPage from './permission/PermissionPage'
import DirectoryPage from './portal/DirectoryPage'
import UserHomePage from './portal/UserHomePage'
import RolePage from './role/RolePage'
import OrgChartPage from './org/OrgChartPage'
import PositionPage from './position/PositionPage'

function NotFoundPage() {
  const home = useHome()
  return (
    <FullPageMessage
      code="404"
      title="Không tìm thấy trang"
      description="Đường dẫn này không tồn tại hoặc đã được đổi."
      action={<Link to={home} className="text-sm font-medium text-brand-700 underline">Về trang chủ</Link>}
    />
  )
}

// Toàn bộ route của ứng dụng nằm ở đây — xem docs/PAGES.md
// Hai giao diện: "/" cho nhân viên (UserLayout), "/admin" cho quản trị viên / nhân sự (AdminLayout).
export default function App() {
  return (
    <ErrorBoundary>
      <BrowserRouter>
        <ToastProvider>
          <AuthProvider>
            <Routes>
              <Route element={<GuestOnly />}>
                <Route path="/login" element={<LoginPage />} />
              </Route>
              <Route element={<RequireAuth />}>
                <Route path={FIRST_PASSWORD_PATH} element={<FirstPasswordPage />} />
                {/* Bản in hợp đồng: không có menu để in gọn trên khổ A4 */}
                <Route path="/contracts/:id/print" element={<ContractPrintPage mine />} />
                <Route path="/admin/contracts/:id/print" element={<RequirePermission path="/api/contracts"><ContractPrintPage /></RequirePermission>} />
                <Route element={<UserLayout />}>
                  <Route index element={<UserHomePage />} />
                  <Route path="/attendance" element={<MyAttendancePage />} />
                  <Route path="/leaves" element={<MyLeavesPage />} />
                  <Route path="/payslips" element={<MyPayslipsPage />} />
                  <Route path="/announcements" element={<MyAnnouncementsPage />} />
                  <Route path="/announcements/:id" element={<AnnouncementDetailPage />} />
                  <Route path="/directory" element={<RequirePermission path="/api/directory"><DirectoryPage /></RequirePermission>} />
                  <Route path="/org" element={<RequirePermission path="/api/departments"><OrgChartPage /></RequirePermission>} />
                  <Route path="/profile" element={<ProfilePage />} />
                  <Route path="*" element={<NotFoundPage />} />
                </Route>
                <Route path="/admin" element={<RequireAdmin />}>
                  <Route element={<AdminLayout />}>
                    <Route index element={<DashboardPage />} />
                    <Route path="profile" element={<ProfilePage />} />
                    <Route path="employees" element={<RequirePermission path="/api/users"><EmployeeListPage /></RequirePermission>} />
                    <Route path="employees/:id" element={<RequirePermission path="/api/users"><EmployeeProfilePage /></RequirePermission>} />
                    <Route path="departments" element={<RequirePermission path="/api/departments"><DepartmentPage /></RequirePermission>} />
                    <Route path="positions" element={<RequirePermission path="/api/positions"><PositionPage /></RequirePermission>} />
                    <Route path="org" element={<RequirePermission path="/api/departments"><OrgChartPage /></RequirePermission>} />
                    <Route path="contracts" element={<RequirePermission path="/api/contracts"><ContractListPage /></RequirePermission>} />
                    <Route path="decisions" element={<RequirePermission path="/api/decisions"><DecisionListPage /></RequirePermission>} />
                    <Route path="payroll" element={<RequirePermission path="/api/payroll-periods"><PayrollListPage /></RequirePermission>} />
                    <Route path="payroll/:id" element={<RequirePermission path="/api/payroll-periods"><PayrollDetailPage /></RequirePermission>} />
                    <Route path="rewards" element={<RequirePermission path="/api/rewards"><RewardPage /></RequirePermission>} />
                    <Route path="assets" element={<RequirePermission path="/api/assets"><AssetPage /></RequirePermission>} />
                    <Route path="announcements" element={<RequirePermission path="/api/announcements"><AnnouncementPage /></RequirePermission>} />
                    <Route path="reports" element={<RequirePermission path="/api/reports/headcount"><ReportsPage /></RequirePermission>} />
                    <Route path="attendance" element={<RequirePermission path="/api/attendances"><TimesheetPage /></RequirePermission>} />
                    <Route path="leaves" element={<RequirePermission path="/api/leaves"><LeaveReviewPage /></RequirePermission>} />
                    <Route path="leave-balances" element={<RequirePermission path="/api/leave-balances"><LeaveBalancePage /></RequirePermission>} />
                    <Route path="shifts" element={<RequirePermission path="/api/shifts"><ShiftPage /></RequirePermission>} />
                    <Route path="holidays" element={<RequirePermission path="/api/holidays"><HolidayPage /></RequirePermission>} />
                    <Route path="companies" element={<RequirePermission path="/api/companies"><CompanyPage /></RequirePermission>} />
                    <Route path="roles" element={<RequirePermission path="/api/roles"><RolePage /></RequirePermission>} />
                    <Route path="permissions" element={<RequirePermission path="/api/permissions"><PermissionPage /></RequirePermission>} />
                    <Route path="*" element={<NotFoundPage />} />
                  </Route>
                </Route>
              </Route>
            </Routes>
          </AuthProvider>
        </ToastProvider>
      </BrowserRouter>
    </ErrorBoundary>
  )
}

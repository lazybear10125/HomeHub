import {
  Bell,
  Bot,
  Building2,
  Car,
  CreditCard,
  FileBarChart2,
  FileCheck2,
  FileSpreadsheet,
  FileText,
  Gauge,
  Home,
  Layers,
  Megaphone,
  MessageSquareWarning,
  Receipt,
  Settings,
  ShieldCheck,
  UserCheck,
  Users,
  Wrench,
} from 'lucide-react';

export function getMenuSections(roles = []) {
  if (roles.includes('ADMIN') || roles.includes('MANAGER')) {
    const isAdmin = roles.includes('ADMIN');
    const systemItems = [
      ...(isAdmin ? [{ to: '/admin/users', label: 'Tài khoản & Quyền', icon: ShieldCheck }] : []),
      {
        to: '/admin/integrations/google-sheets',
        label: 'Google Sheets Sync',
        icon: FileSpreadsheet,
      },
      ...(isAdmin ? [{ to: '/admin/settings', label: 'Cấu hình & Nhật ký', icon: Settings }] : []),
      { to: '/admin/profile', label: 'Hồ sơ cá nhân', icon: UserCheck },
    ];

    return {
      standalone: [{ to: '/admin/dashboard', label: 'Tổng quan', icon: Home }],
      groups: [
        {
          id: 'building',
          label: 'Tòa nhà & Cư dân',
          items: [
            { to: '/admin/floors', label: 'Quản lý tầng', icon: Layers },
            { to: '/admin/apartments', label: 'Quản lý căn hộ', icon: Building2 },
            { to: '/admin/residents', label: 'Quản lý cư dân', icon: Users },
            {
              to: '/admin/residency-requests',
              label: 'Duyệt hồ sơ cư trú',
              icon: FileCheck2,
            },
            { to: '/admin/contracts', label: 'Hợp đồng căn hộ', icon: FileCheck2 },
            { to: '/admin/vehicles', label: 'Phương tiện', icon: Car },
          ],
        },
        {
          id: 'operations',
          label: 'Vận hành & Bảo trì',
          items: [
            {
              to: '/admin/complaints',
              label: 'Phản ánh cư dân',
              icon: MessageSquareWarning,
            },
            { to: '/admin/technicians', label: 'Kỹ thuật viên', icon: Wrench },
            { to: '/admin/maintenance', label: 'Bảo trì thiết bị', icon: Wrench },
            { to: '/admin/inspections', label: 'Nghiệm thu công việc AI', icon: FileCheck2 },
          ],
        },
        {
          id: 'hvac',
          label: 'Smart HVAC',
          items: [
            { to: '/admin/hvac/dashboard', label: 'Tổng quan HVAC', icon: Gauge },
            { to: '/admin/hvac/equipment', label: 'Quản lý thiết bị', icon: Building2 },
            { to: '/admin/hvac/monitoring', label: 'Giám sát HVAC', icon: Layers },
            { to: '/admin/hvac/ai', label: 'AI tối ưu HVAC', icon: Bot },
            { to: '/admin/hvac/schedules', label: 'Lịch vận hành', icon: FileCheck2 },
            { to: '/admin/hvac/maintenance', label: 'Bảo trì HVAC', icon: Wrench },
          ],
        },
        {
          id: 'finance',
          label: 'Tài chính & Tiện ích',
          items: [
            { to: '/admin/fees', label: 'Danh mục phí', icon: Receipt },
            {
              to: '/admin/utility-readings',
              label: 'Chỉ số Điện / Nước',
              icon: Gauge,
            },
            { to: '/admin/invoices', label: 'Hóa đơn', icon: FileText },
            { to: '/admin/payments', label: 'Thanh toán', icon: CreditCard },
            { to: '/admin/reports', label: 'Báo cáo tài chính', icon: FileBarChart2 },
          ],
        },
        {
          id: 'communication',
          label: 'Giao tiếp & Hỗ trợ',
          items: [
            { to: '/admin/announcements', label: 'Thông báo chung', icon: Megaphone },
            { to: '/admin/documents', label: 'Tài liệu & Nội quy', icon: FileText },
            { to: '/admin/notifications', label: 'Thông báo của tôi', icon: Bell },
            { to: '/admin/ai-assistant', label: 'Hỏi đáp HomeHub AI', icon: Bot },
          ],
        },
        {
          id: 'system',
          label: 'Hệ thống',
          items: systemItems,
        },
      ],
    };
  }

  if (roles.includes('ACCOUNTANT')) {
    return {
      standalone: [{ to: '/accountant/dashboard', label: 'Tổng quan tài chính', icon: Home }],
      groups: [
        {
          id: 'acc-finance',
          label: 'Tài chính & Thu phí',
          items: [
            { to: '/accountant/fees', label: 'Danh mục phí', icon: Receipt },
            {
              to: '/accountant/utility-readings',
              label: 'Chỉ số Điện / Nước',
              icon: Gauge,
            },
            { to: '/accountant/invoices', label: 'Hóa đơn', icon: FileText },
            {
              to: '/accountant/payments',
              label: 'Thanh toán & Đối soát',
              icon: CreditCard,
            },
            { to: '/accountant/reports', label: 'Báo cáo doanh thu', icon: FileBarChart2 },
            { to: '/accountant/hvac/maintenance', label: 'Chi phí bảo trì HVAC', icon: Wrench },
          ],
        },
        {
          id: 'acc-tools',
          label: 'Tiện ích & Cá nhân',
          items: [
            {
              to: '/accountant/integrations/google-sheets',
              label: 'Google Sheets Sync',
              icon: FileSpreadsheet,
            },
            {
              to: '/accountant/ai-assistant',
              label: 'Hỏi đáp HomeHub AI',
              icon: Bot,
            },
            { to: '/accountant/notifications', label: 'Thông báo', icon: Bell },
            { to: '/accountant/profile', label: 'Hồ sơ cá nhân', icon: UserCheck },
          ],
        },
      ],
    };
  }

  if (roles.includes('TECHNICIAN')) {
    return {
      standalone: [{ to: '/technician/dashboard', label: 'Tổng quan công việc', icon: Home }],
      groups: [
        {
          id: 'tech-work',
          label: 'Kỹ thuật & Hiện trường',
          items: [
            { to: '/technician/tasks', label: 'Công việc được giao', icon: Wrench },
            {
              to: '/technician/maintenance',
              label: 'Bảo trì thiết bị',
              icon: Wrench,
            },
            {
              to: '/technician/inspections',
              label: 'Nghiệm thu công việc AI',
              icon: FileCheck2,
            },
            {
              to: '/technician/utility-readings',
              label: 'Ghi chỉ số Điện / Nước',
              icon: Gauge,
            },
          ],
        },
        {
          id: 'tech-hvac',
          label: 'Smart HVAC',
          items: [
            { to: '/technician/hvac/equipment', label: 'Quản lý thiết bị', icon: Building2 },
            { to: '/technician/hvac/monitoring', label: 'Giám sát HVAC', icon: Gauge },
            { to: '/technician/hvac/maintenance', label: 'Bảo trì thiết bị', icon: Wrench },
          ],
        },
        {
          id: 'tech-tools',
          label: 'Tiện ích & Cá nhân',
          items: [
            {
              to: '/technician/integrations/google-sheets',
              label: 'Google Sheets Sync',
              icon: FileSpreadsheet,
            },
            {
              to: '/technician/ai-assistant',
              label: 'Hỏi đáp HomeHub AI',
              icon: Bot,
            },
            { to: '/technician/notifications', label: 'Thông báo', icon: Bell },
            { to: '/technician/profile', label: 'Hồ sơ cá nhân', icon: UserCheck },
          ],
        },
      ],
    };
  }

  return {
    standalone: [{ to: '/resident/dashboard', label: 'Trang chủ cư dân', icon: Home }],
    groups: [
      {
        id: 'res-home',
        label: 'Căn hộ & Cư trú',
        items: [
          { to: '/resident/apartment', label: 'Căn hộ của tôi', icon: Building2 },
          { to: '/resident/contracts', label: 'Hợp đồng của tôi', icon: FileCheck2 },
          { to: '/resident/vehicles', label: 'Phương tiện', icon: Car },
        ],
      },
      {
        id: 'res-billing',
        label: 'Hóa đơn & Tiện ích',
        items: [
          { to: '/resident/invoices', label: 'Hóa đơn & Thanh toán', icon: FileText },
          {
            to: '/resident/utility-readings',
            label: 'Chỉ số Điện / Nước',
            icon: Gauge,
          },
        ],
      },
      {
        id: 'res-support',
        label: 'Phản ánh & Thông tin',
        items: [
          {
            to: '/resident/complaints',
            label: 'Phản ánh của tôi',
            icon: MessageSquareWarning,
          },
          { to: '/resident/documents', label: 'Nội quy & Tài liệu', icon: FileText },
          { to: '/resident/ai-assistant', label: 'Hỏi đáp HomeHub AI', icon: Bot },
          { to: '/resident/notifications', label: 'Thông báo', icon: Bell },
          { to: '/resident/profile', label: 'Thông tin cá nhân', icon: UserCheck },
        ],
      },
    ],
  };
}

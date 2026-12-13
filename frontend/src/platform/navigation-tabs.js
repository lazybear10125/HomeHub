export function getPrimaryBottomTabSpecs(roles = []) {
  if (roles.includes('ADMIN') || roles.includes('MANAGER')) {
    return [
      { to: '/admin/dashboard', label: 'Tổng quan', iconKey: 'home' },
      { to: '/admin/residents', label: 'Cư dân', iconKey: 'users' },
      { to: '/admin/complaints', label: 'Phản ánh', iconKey: 'complaint' },
      { to: '/admin/invoices', label: 'Hóa đơn', iconKey: 'invoice' },
    ];
  }
  if (roles.includes('ACCOUNTANT')) {
    return [
      { to: '/accountant/dashboard', label: 'Tổng quan', iconKey: 'home' },
      { to: '/accountant/utility-readings', label: 'Chỉ số', iconKey: 'gauge' },
      { to: '/accountant/invoices', label: 'Hóa đơn', iconKey: 'invoice' },
      { to: '/accountant/payments', label: 'Thu phí', iconKey: 'payment' },
    ];
  }
  if (roles.includes('TECHNICIAN')) {
    return [
      { to: '/technician/dashboard', label: 'Tổng quan', iconKey: 'home' },
      { to: '/technician/tasks', label: 'Nhiệm vụ', iconKey: 'wrench' },
      { to: '/technician/utility-readings', label: 'Chỉ số', iconKey: 'gauge' },
      { to: '/technician/maintenance', label: 'Bảo trì', iconKey: 'wrench' },
    ];
  }
  return [
    { to: '/resident/dashboard', label: 'Trang chủ', iconKey: 'home' },
    { to: '/resident/invoices', label: 'Hóa đơn', iconKey: 'receipt' },
    { to: '/resident/complaints', label: 'Phản ánh', iconKey: 'complaint' },
    { to: '/resident/ai-assistant', label: 'Trợ lý AI', iconKey: 'bot' },
  ];
}

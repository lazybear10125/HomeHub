import { Building2, MessageSquareWarning, Receipt } from 'lucide-react';
import { HomeHubLogo } from '../HomeHubLogo';
import { BuildingIllustration } from './BuildingIllustration';

const HIGHLIGHTS = [
  {
    icon: Building2,
    title: 'Căn hộ & Cư dân tập trung',
    description: 'Quản lý tầng, căn hộ, lịch sử cư trú và phương tiện minh bạch.',
  },
  {
    icon: MessageSquareWarning,
    title: 'Tiếp nhận & Xử lý phản ánh',
    description: 'Phân công kỹ thuật viên, theo dõi tiến độ và nghiệm thu rõ ràng.',
  },
  {
    icon: Receipt,
    title: 'Hóa đơn & Công nợ tự động',
    description: 'Lập hóa đơn định kỳ, đối soát thanh toán và báo cáo doanh thu.',
  },
];

export function LoginShowcase() {
  return (
    <aside className="hidden lg:flex lg:col-span-6 flex-col justify-between bg-ocean-primary-strong text-white p-10 border-r border-ocean-border/15">
      <div className="flex items-center justify-between gap-4">
        <div className="inline-flex items-center gap-3">
          <HomeHubLogo size={38} />
          <div>
            <div className="text-base font-semibold text-white tracking-tight">HomeHub</div>
            <div className="text-xs text-ocean-primary-soft">BuildingCare Platform</div>
          </div>
        </div>
        <span className="rounded-full border border-white/20 bg-white/10 px-3 py-1 text-xs font-medium text-ocean-surface">
          Apartment OS
        </span>
      </div>

      <div className="my-8 space-y-6">
        <div className="space-y-3">
          <h2 className="text-2xl font-semibold leading-snug text-white">
            Vận hành chung cư hiện đại, kết nối cư dân minh bạch.
          </h2>
          <p className="text-sm leading-relaxed text-ocean-surface-muted">
            Nền tảng quản trị tập trung cho Ban quản lý, Kế toán, Kỹ thuật viên và Cư dân trên một hệ thống thống nhất.
          </p>
        </div>

        <BuildingIllustration />
      </div>

      <div className="space-y-3 border-t border-white/15 pt-6">
        {HIGHLIGHTS.map((item) => {
          const Icon = item.icon;
          return (
            <div key={item.title} className="flex items-start gap-3">
              <div className="mt-0.5 rounded-lg border border-white/15 bg-white/10 p-2 text-ocean-primary-soft shrink-0">
                <Icon className="h-4 w-4" />
              </div>
              <div>
                <div className="text-sm font-medium text-white">{item.title}</div>
                <div className="text-xs text-ocean-surface-muted/90 mt-0.5">{item.description}</div>
              </div>
            </div>
          );
        })}
      </div>
    </aside>
  );
}

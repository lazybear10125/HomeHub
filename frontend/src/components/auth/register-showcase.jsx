import { Building2, MessageSquareWarning } from "lucide-react";
import { HomeHubLogo } from "../home-hub-logo";
import { BuildingIllustration } from "./building-illustration";

function PandaIcon({ className = "h-4 w-4" }) {
  return (
    <svg
      xmlns="http://www.w3.org/2000/svg"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="2"
      strokeLinecap="round"
      strokeLinejoin="round"
      className={className}
      aria-hidden="true"
    >
      <path d="M11.25 17.25h1.5L12 18z" />
      <path d="m15 12 2 2" />
      <path d="M17.902 6.599a8 8 0 0 0-.5-.5" />
      <path d="M2 14.5C2 19.47 6.48 22 12 22s10-2.53 10-7.5a10 10 0 0 0-1.3-4.83 4.5 4.5 0 1 0-7.05-5.5 8 8 0 0 0-3.3 0 4.5 4.5 0 1 0-7.04 5.5A10 10 0 0 0 2 14.5" />
      <path d="M6.099 6.599a8 8 0 0 1 .5-.5" />
      <path d="m9 12-2 2" />
    </svg>
  );
}

const HIGHLIGHTS = [
  {
    icon: Building2,
    title: "Căn hộ & Cư dân tập trung",
    // description:
    //   "Quản lý tầng, căn hộ, lịch sử cư trú và phương tiện minh bạch.",
  },
  {
    icon: MessageSquareWarning,
    title: "Tiếp nhận & Xử lý phản ánh",
    // description:
    //   "Phân công kỹ thuật viên, theo dõi tiến độ và nghiệm thu rõ ràng.",
  },
  {
    icon: PandaIcon,
    title: "GitHub: lazybear10125",
    description: "https://github.com/lazybear10125/HomeHub",
  },
];

export function RegisterShowcase() {
  return (
    <aside className="hidden lg:flex lg:col-span-6 flex-col justify-between bg-ocean-primary-strong text-white p-10 border-r border-ocean-border/15">
      <div className="flex items-center justify-between gap-4">
        <div className="inline-flex items-center gap-3">
          <HomeHubLogo size={38} />
          <div>
            <div className="text-base font-semibold text-white tracking-tight">
              HomeHub
            </div>
            <div className="text-xs text-ocean-primary-soft">
              BuildingCare Platform
            </div>
          </div>
        </div>
        {/* <span className="rounded-full border border-white/20 bg-white/10 px-3 py-1 text-xs font-medium text-ocean-surface">
          Apartment OS
        </span> */}
      </div>

      <div className="my-8 space-y-6">
        {/* <div className="space-y-3">
          <h2 className="text-2xl font-semibold leading-snug text-white">
            Tham gia cổng cư dân HomeHub chỉ trong vài bước.
          </h2>
          <p className="text-sm leading-relaxed text-ocean-surface-muted">
            Đăng ký tài khoản cư dân để theo dõi thông tin căn hộ, hóa đơn dịch
            vụ và gửi phản ánh trực tiếp tới Ban quản lý.
          </p>
        </div> */}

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
                <div className="text-sm font-medium text-white">
                  {item.title}
                </div>
                <div className="text-xs text-ocean-surface-muted/90 mt-0.5">
                  {item.description}
                </div>
              </div>
            </div>
          );
        })}
      </div>
    </aside>
  );
}

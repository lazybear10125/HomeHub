import { AlertCircle } from "lucide-react";
import { HomeHubLogo } from "../home-hub-logo";
import { NetworkStatusBanner } from "../network-status-banner";
import { LoginShowcase } from "./login-showcase";

export function AuthLayout({
  showcase,
  headerIcon: HeaderIcon,
  title,
  subtitle,
  serverError,
  footer,
  children,
}) {
  return (
    <div className="min-h-screen bg-ocean-surface flex items-center justify-center p-4 sm:p-6 lg:p-8">
      <div className="w-full max-w-5xl rounded-2xl bg-white border border-ocean-border/15 shadow-sm overflow-hidden grid grid-cols-1 lg:grid-cols-12">
        {showcase || <LoginShowcase />}

        <section className="lg:col-span-6 p-6 sm:p-10 lg:p-12 flex flex-col justify-center bg-white">
          <div className="w-full max-w-md mx-auto">
            <div className="flex items-center gap-3 mb-7">
              <HomeHubLogo size={44} />
              <div>
                <div className="text-base font-semibold text-ocean-text">
                  HomeHub · BuildingCare
                </div>
                <div className="text-xs text-ocean-text/65">
                  Hệ thống quản lý chung cư
                </div>
              </div>
            </div>

            <div className="mb-6">
              {HeaderIcon && (
                <div className="mb-4 inline-flex h-11 w-11 items-center justify-center rounded-xl border border-ocean-primary/20 bg-ocean-surface text-ocean-primary">
                  <HeaderIcon className="h-5 w-5" />
                </div>
              )}
              <h1 className="text-2xl font-semibold text-ocean-text tracking-tight">
                {title}
              </h1>
              {subtitle && (
                <p className="text-sm text-ocean-text/70 mt-1.5">{subtitle}</p>
              )}
            </div>

            {serverError && (
              <div
                role="alert"
                className="mb-5 flex items-start gap-2.5 rounded-lg border border-semantic-danger/30 bg-red-50 px-3.5 py-3 text-sm text-semantic-danger"
              >
                <AlertCircle className="h-4 w-4 mt-0.5 shrink-0" />
                <span>{serverError}</span>
              </div>
            )}

            <div className="mb-4 -mx-1 rounded-xl overflow-hidden">
              <NetworkStatusBanner />
            </div>

            {children}

            {footer && <div className="mt-7">{footer}</div>}
          </div>
        </section>
      </div>
    </div>
  );
}

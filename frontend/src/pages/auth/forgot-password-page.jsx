import { useState } from "react";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { Link } from "react-router-dom";
import { ArrowLeft, CheckCircle2, KeyRound, Mail, Send } from "lucide-react";
import { forgotPasswordSchema } from "../../schemas/forms";
import { authApi } from "../../services/endpoints";
import { authAlert, mapAuthApiError } from "../../utils/swal";
import { Button } from "../../components/ui";
import { AuthLayout } from "../../components/auth/auth-layout";
import { AuthInput } from "../../components/auth/auth-input";
import { AuthButton } from "../../components/auth/auth-button";
import { LoginShowcase } from "../../components/auth/login-showcase";

export function ForgotPasswordPage() {
  const [submittedEmail, setSubmittedEmail] = useState("");

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm({
    resolver: zodResolver(forgotPasswordSchema),
    defaultValues: { email: "" },
  });

  const onSubmit = async (values) => {
    const email = values.email.trim();
    try {
      await authApi.forgotPassword({ email });
      setSubmittedEmail(email);
      await authAlert.success({
        title: "Đã gửi yêu cầu",
        text: "Nếu email tồn tại trong hệ thống, hướng dẫn đặt lại mật khẩu đã được gửi tới hộp thư của bạn.",
        confirmButtonText: "Đã hiểu",
      });
    } catch (err) {
      await authAlert.error({
        title: "Không thể gửi yêu cầu",
        text: mapAuthApiError(
          err,
          "Không thể gửi yêu cầu đặt lại mật khẩu lúc này. Vui lòng thử lại sau.",
        ),
      });
    }
  };

  const handleTryAnother = () => {
    setSubmittedEmail("");
    reset({ email: "" });
  };

  return (
    <AuthLayout
      showcase={<LoginShowcase />}
      headerIcon={KeyRound}
      title="Quên mật khẩu?"
      subtitle="Nhập địa chỉ email đã đăng ký tài khoản để nhận hướng dẫn đặt lại mật khẩu."
      footer={
        <div className="border-t border-ocean-border/10 pt-5 text-center">
          <Link
            to="/login"
            className="inline-flex items-center gap-1.5 text-xs font-semibold text-ocean-primary hover:text-ocean-primary-strong hover:underline transition-colors duration-fast"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            <span>Quay lại đăng nhập</span>
          </Link>
        </div>
      }
    >
      {submittedEmail ? (
        <div className="space-y-5">
          <div
            role="status"
            className="rounded-xl border border-semantic-success/25 bg-green-50/70 p-4 text-sm text-ocean-text space-y-2"
          >
            <div className="flex items-center gap-2 font-semibold text-semantic-success">
              <CheckCircle2 className="h-4 w-4 shrink-0" />
              <span>Kiểm tra hộp thư của bạn</span>
            </div>
            <p className="text-xs text-ocean-text/80 leading-relaxed">
              Nếu địa chỉ email{" "}
              <span className="font-medium text-ocean-text">
                {submittedEmail}
              </span>{" "}
              được liên kết với tài khoản BuildingCare đang hoạt động, chúng tôi
              đã gửi liên kết đặt lại mật khẩu tới hộp thư của bạn. Vui lòng
              kiểm tra cả thư mục Spam/Thư rác.
            </p>
          </div>

          <div className="flex flex-col sm:flex-row gap-2.5">
            <Link to="/login" className="flex-1">
              <Button size="md" className="w-full h-11 font-semibold">
                Quay lại đăng nhập
              </Button>
            </Link>
            <Button
              variant="secondary"
              size="md"
              onClick={handleTryAnother}
              className="h-11"
            >
              Thử email khác
            </Button>
          </div>
        </div>
      ) : (
        <form
          onSubmit={handleSubmit(onSubmit)}
          className="space-y-4"
          noValidate
        >
          <AuthInput
            id="forgot-email"
            label="Email đã đăng ký"
            required
            icon={Mail}
            type="email"
            autoComplete="email"
            placeholder="name@example.com"
            error={errors.email?.message}
            {...register("email")}
          />

          <AuthButton
            icon={Send}
            loading={isSubmitting}
            loadingText="Đang gửi yêu cầu..."
          >
            Gửi yêu cầu đặt lại mật khẩu
          </AuthButton>
        </form>
      )}
    </AuthLayout>
  );
}

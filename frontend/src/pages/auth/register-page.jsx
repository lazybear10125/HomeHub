import { useState } from "react";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { Link, useNavigate } from "react-router-dom";
import { Lock, Mail, Phone, User, UserPlus } from "lucide-react";
import { registerSchema } from "../../schemas/forms";
import { useAuth, getHomePathForUser } from "../../contexts/auth-context";
import { authAlert, mapAuthApiError } from "../../utils/swal";
import { Button } from "../../components/ui";
import { Modal } from "../../components/modal";
import { AuthLayout } from "../../components/auth/auth-layout";
import { AuthInput } from "../../components/auth/auth-input";
import { AuthButton } from "../../components/auth/auth-button";
import { RegisterShowcase } from "../../components/auth/register-showcase";

export function RegisterPage() {
  const { register: registerAccount } = useAuth();
  const navigate = useNavigate();
  const [policyModal, setPolicyModal] = useState(null);

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm({
    resolver: zodResolver(registerSchema),
    defaultValues: {
      fullName: "",
      email: "",
      phone: "",
      password: "",
      confirmPassword: "",
      acceptTerms: false,
    },
  });

  const onSubmit = async (values) => {
    try {
      const payload = {
        fullName: values.fullName.trim(),
        email: values.email.trim(),
        phone: values.phone,
        password: values.password,
        confirmPassword: values.confirmPassword,
      };
      const user = await registerAccount(payload);
      await authAlert.success({
        title: "Đăng ký thành công",
        text: `Chào mừng ${user.fullName}. Tài khoản cư dân của bạn đã sẵn sàng.`,
        confirmButtonText: "Vào cổng cư dân",
      });
      navigate(getHomePathForUser(user), { replace: true });
    } catch (err) {
      await authAlert.error({
        title: "Đăng ký không thành công",
        text: mapAuthApiError(err, "Đăng ký tài khoản thất bại"),
      });
    }
  };

  return (
    <>
      <AuthLayout
        showcase={<RegisterShowcase />}
        title="Đăng ký tài khoản"
        // subtitle="Tạo tài khoản cư dân mới để truy cập cổng dịch vụ HomeHub."
        footer={
          <p className="border-t border-ocean-border/10 pt-5 text-center text-xs text-ocean-text/60">
            Đã có tài khoản?{" "}
            <Link
              to="/login"
              className="text-ocean-primary font-semibold hover:text-ocean-primary-strong hover:underline transition-colors duration-fast"
            >
              Đăng nhập
            </Link>
          </p>
        }
      >
        <form
          onSubmit={handleSubmit(onSubmit)}
          className="space-y-4"
          noValidate
        >
          <AuthInput
            id="register-fullname"
            label="Họ và tên"
            required
            icon={User}
            type="text"
            autoComplete="name"
            placeholder="Nguyễn Văn A"
            error={errors.fullName?.message}
            {...register("fullName")}
          />

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <AuthInput
              id="register-email"
              label="Email"
              required
              icon={Mail}
              type="email"
              autoComplete="email"
              placeholder="name@example.com"
              error={errors.email?.message}
              {...register("email")}
            />

            <AuthInput
              id="register-phone"
              label="Số điện thoại"
              required
              icon={Phone}
              type="tel"
              autoComplete="tel"
              placeholder="0901234567"
              error={errors.phone?.message}
              {...register("phone")}
            />
          </div>

          <div className="space-y-1">
            <AuthInput
              id="register-password"
              label="Mật khẩu"
              required
              icon={Lock}
              allowPasswordToggle
              autoComplete="new-password"
              placeholder="Tối thiểu 8 ký tự"
              error={errors.password?.message}
              {...register("password")}
            />
            {!errors.password && (
              <p className="text-[11px] text-ocean-text/55">
                Tối thiểu 8 ký tự, gồm chữ hoa, chữ thường và chữ số.
              </p>
            )}
          </div>

          <AuthInput
            id="register-confirm-password"
            label="Xác nhận mật khẩu"
            required
            icon={Lock}
            allowPasswordToggle
            autoComplete="new-password"
            placeholder="Nhập lại mật khẩu"
            error={errors.confirmPassword?.message}
            {...register("confirmPassword")}
          />

          <div className="space-y-1.5 pt-0.5">
            <label className="flex items-start gap-2.5 text-xs text-ocean-text/80 cursor-pointer select-none leading-relaxed">
              <input
                id="register-terms"
                type="checkbox"
                aria-invalid={Boolean(errors.acceptTerms)}
                className="mt-0.5 h-4 w-4 rounded border-ocean-border/30 text-ocean-primary focus:ring-ocean-primary shrink-0"
                {...register("acceptTerms")}
              />
              <span>
                Tôi đồng ý với{" "}
                <button
                  type="button"
                  onClick={() => setPolicyModal("terms")}
                  className="font-medium text-ocean-primary hover:text-ocean-primary-strong hover:underline focus-visible:outline-none focus-visible:ring-1 focus-visible:ring-ocean-primary rounded"
                >
                  Điều khoản sử dụng
                </button>{" "}
                và{" "}
                <button
                  type="button"
                  onClick={() => setPolicyModal("privacy")}
                  className="font-medium text-ocean-primary hover:text-ocean-primary-strong hover:underline focus-visible:outline-none focus-visible:ring-1 focus-visible:ring-ocean-primary rounded"
                >
                  Chính sách bảo mật
                </button>{" "}
                của BuildingCare.
              </span>
            </label>
            {errors.acceptTerms && (
              <p role="alert" className="text-xs text-semantic-danger">
                {errors.acceptTerms.message}
              </p>
            )}
          </div>

          <AuthButton
            icon={UserPlus}
            loading={isSubmitting}
            loadingText="Đang đăng ký..."
            className="mt-1"
          >
            Đăng ký
          </AuthButton>
        </form>
      </AuthLayout>

      <Modal
        open={Boolean(policyModal)}
        onClose={() => setPolicyModal(null)}
        title={
          policyModal === "terms"
            ? "Điều khoản sử dụng BuildingCare"
            : "Chính sách bảo mật thông tin"
        }
        footer={
          <div className="flex justify-end">
            <Button size="sm" onClick={() => setPolicyModal(null)}>
              Đã hiểu
            </Button>
          </div>
        }
      >
        {policyModal === "terms" ? (
          <div className="space-y-3 text-sm text-ocean-text/80 leading-relaxed">
            <p>
              Tài khoản đăng ký công khai được cấp mặc định với vai trò{" "}
              <strong>Cư dân (RESIDENT)</strong> để theo dõi thông tin căn hộ,
              hóa đơn dịch vụ và gửi phản ánh tới Ban quản lý tòa nhà.
            </p>
            <p>
              Cư dân cam kết cung cấp họ tên, email và số điện thoại chính xác
              để Ban quản lý đối chiếu và liên kết hồ sơ căn hộ tương ứng.
            </p>
            <p>
              Các tài khoản quản trị và nhân sự vận hành (Ban quản lý, Kế toán,
              Kỹ thuật viên) được cấp phát nội bộ bởi Quản trị viên hệ thống.
            </p>
          </div>
        ) : (
          <div className="space-y-3 text-sm text-ocean-text/80 leading-relaxed">
            <p>
              Thông tin cá nhân của cư dân (họ tên, email, số điện thoại) chỉ
              được sử dụng phục vụ công tác quản lý vận hành, thông báo hóa đơn
              và xử lý phản ánh trong phạm vi tòa nhà.
            </p>
            <p>
              Mật khẩu của bạn được mã hóa BCrypt trước khi lưu trữ và không bao
              giờ được chia sẻ cho bên thứ ba nếu không có sự đồng ý hoặc yêu
              cầu hợp pháp.
            </p>
          </div>
        )}
      </Modal>
    </>
  );
}

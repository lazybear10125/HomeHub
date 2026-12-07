import { z } from 'zod';

export const loginSchema = z.object({
  username: z.string().trim().min(1, 'Vui lòng nhập tên đăng nhập'),
  password: z.string().min(1, 'Vui lòng nhập mật khẩu'),
});

export const changePasswordSchema = z
  .object({
    currentPassword: z.string().min(1, 'Nhập mật khẩu hiện tại'),
    newPassword: z.string().min(6, 'Mật khẩu mới tối thiểu 6 ký tự'),
    confirmPassword: z.string().min(1, 'Xác nhận mật khẩu mới'),
  })
  .refine((data) => data.newPassword === data.confirmPassword, {
    message: 'Mật khẩu xác nhận không khớp',
    path: ['confirmPassword'],
  });

export const floorSchema = z.object({
  floorNumber: z.coerce.number().int('Số tầng phải là số nguyên'),
  name: z.string().trim().min(1, 'Tên tầng không được để trống'),
  description: z.string().optional(),
  status: z.string().default('ACTIVE'),
});

export const apartmentSchema = z.object({
  floorId: z.coerce.number().positive('Chọn tầng'),
  apartmentCode: z.string().trim().min(1, 'Mã căn hộ không được để trống'),
  area: z.coerce.number().min(10, 'Diện tích tối thiểu 10 m²'),
  roomCount: z.coerce.number().int().min(1, 'Số phòng tối thiểu là 1'),
  status: z.enum(['EMPTY', 'OCCUPIED', 'MAINTENANCE']),
  note: z.string().optional(),
});

export const residentSchema = z.object({
  fullName: z.string().trim().min(1, 'Họ tên không được để trống'),
  idCardNumber: z.string().trim().min(6, 'CCCD/CMND tối thiểu 6 ký tự'),
  phone: z.string().trim().min(8, 'Số điện thoại không hợp lệ'),
  email: z.string().email('Email không hợp lệ').or(z.literal('')).optional(),
  gender: z.string().optional(),
  hometown: z.string().optional(),
  dateOfBirth: z.string().optional(),
  userId: z.string().optional(),
});

export const vehicleSchema = z.object({
  apartmentId: z.coerce.number().positive('Chọn căn hộ'),
  vehicleType: z.enum(['MOTORBIKE', 'CAR', 'OTHER']),
  licensePlate: z.string().trim().min(4, 'Biển số xe không hợp lệ'),
  brand: z.string().optional(),
  model: z.string().optional(),
  color: z.string().optional(),
  note: z.string().optional(),
});

export const complaintSchema = z.object({
  apartmentId: z.coerce.number().positive('Vui lòng chọn căn hộ'),
  categoryId: z.coerce.number().positive('Vui lòng chọn danh mục'),
  title: z.string().trim().min(3, 'Tiêu đề tối thiểu 3 ký tự').max(200),
  description: z.string().trim().min(5, 'Mô tả chi tiết tối thiểu 5 ký tự'),
  locationDetail: z.string().optional(),
  priority: z.enum(['LOW', 'MEDIUM', 'HIGH', 'URGENT']).default('MEDIUM'),
});

export const feeTypeSchema = z.object({
  code: z.string().trim().min(2, 'Mã phí tối thiểu 2 ký tự'),
  name: z.string().trim().min(2, 'Tên loại phí không được để trống'),
  unit: z.string().trim().min(1, 'Đơn vị tính không được để trống'),
  calculationMethod: z.enum(['FIXED', 'PER_SQM', 'PER_VEHICLE', 'USAGE']),
  defaultUnitPrice: z.coerce.number().min(0, 'Đơn giá không được âm'),
  category: z.enum(['MANAGEMENT', 'MOTORBIKE_PARKING', 'CAR_PARKING', 'ELECTRICITY', 'WATER', 'OTHER']),
  active: z.boolean().default(true),
  description: z.string().optional(),
});

import { z } from 'zod';

const STRONG_PASSWORD_REGEX = /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d).{8,100}$/;
const STRONG_PASSWORD_MSG = 'Mật khẩu tối thiểu 8 ký tự, gồm chữ hoa, chữ thường và chữ số';

export const loginSchema = z.object({
  username: z.string().trim().min(1, 'Vui lòng nhập email hoặc tên đăng nhập'),
  password: z.string().min(1, 'Vui lòng nhập mật khẩu'),
});

export const registerSchema = z
  .object({
    fullName: z
      .string()
      .trim()
      .min(2, 'Họ và tên tối thiểu 2 ký tự')
      .max(120, 'Họ và tên tối đa 120 ký tự'),
    email: z
      .string()
      .trim()
      .min(1, 'Vui lòng nhập email')
      .email('Email không hợp lệ')
      .max(120, 'Email tối đa 120 ký tự'),
    phone: z
      .string()
      .trim()
      .transform((val) => val.replace(/[\s.-]/g, ''))
      .refine((val) => val.length > 0, 'Vui lòng nhập số điện thoại')
      .refine(
        (val) => /^(0|\+84)[0-9]{8,10}$/.test(val),
        'Số điện thoại không hợp lệ (VD: 0901234567)',
      ),
    password: z.string().regex(STRONG_PASSWORD_REGEX, STRONG_PASSWORD_MSG),
    confirmPassword: z.string().min(1, 'Vui lòng xác nhận mật khẩu'),
    acceptTerms: z.boolean().refine((val) => val === true, {
      message: 'Vui lòng đồng ý với điều khoản sử dụng và chính sách bảo mật',
    }),
  })
  .refine((data) => data.password === data.confirmPassword, {
    message: 'Mật khẩu xác nhận không khớp',
    path: ['confirmPassword'],
  });

export const forgotPasswordSchema = z.object({
  email: z
    .string()
    .trim()
    .min(1, 'Vui lòng nhập email đã đăng ký')
    .email('Email không hợp lệ')
    .max(120, 'Email tối đa 120 ký tự'),
});

export const resetPasswordSchema = z
  .object({
    newPassword: z.string().regex(STRONG_PASSWORD_REGEX, STRONG_PASSWORD_MSG),
    confirmPassword: z.string().min(1, 'Vui lòng xác nhận mật khẩu mới'),
  })
  .refine((data) => data.newPassword === data.confirmPassword, {
    message: 'Mật khẩu xác nhận không khớp',
    path: ['confirmPassword'],
  });

export const changePasswordSchema = z
  .object({
    currentPassword: z.string().min(1, 'Nhập mật khẩu hiện tại'),
    newPassword: z.string().regex(STRONG_PASSWORD_REGEX, STRONG_PASSWORD_MSG),
    confirmPassword: z.string().min(1, 'Xác nhận mật khẩu mới'),
  })
  .refine((data) => data.newPassword === data.confirmPassword, {
    message: 'Mật khẩu xác nhận không khớp',
    path: ['confirmPassword'],
  });

export const floorSchema = z.object({
  buildingId: z.coerce.number().positive('Chọn tòa nhà'),
  floorNumber: z.coerce.number().int('Số tầng phải là số nguyên').min(1, 'Số tầng tối thiểu là 1'),
  name: z.string().trim().min(1, 'Tên tầng không được để trống'),
  description: z.string().optional(),
  status: z.string().default('ACTIVE'),
});

export const apartmentSchema = z.object({
  buildingId: z.coerce.number().positive('Chọn tòa nhà'),
  floorNumber: z.coerce
    .number()
    .int('Số tầng phải là số nguyên')
    .min(5, 'Tầng 1–4 là khu thương mại; chỉ tạo căn hộ cư dân từ tầng 5 trở lên'),
  apartmentNumber: z
    .string()
    .trim()
    .min(1, 'Số căn hộ không được để trống')
    .max(10, 'Số căn hộ tối đa 10 ký tự')
    .regex(/^[A-Za-z0-9-]{1,10}$/, "Số căn hộ chỉ gồm chữ cái, số hoặc dấu '-'"),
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
  category: z.enum([
    'MANAGEMENT',
    'MOTORBIKE_PARKING',
    'CAR_PARKING',
    'ELECTRICITY',
    'WATER',
    'OTHER',
  ]),
  active: z.boolean().default(true),
  description: z.string().optional(),
});

export const hvacEquipmentSchema = z.object({
  equipmentCode: z
    .string()
    .trim()
    .min(2, 'Mã thiết bị tối thiểu 2 ký tự')
    .max(40, 'Mã thiết bị tối đa 40 ký tự')
    .regex(/^[A-Za-z0-9_-]{2,40}$/, "Mã thiết bị chỉ gồm chữ, số, '-' hoặc '_'"),
  name: z.string().trim().min(2, 'Tên thiết bị không được để trống').max(150),
  equipmentType: z.enum(['CHILLER', 'AHU', 'FCU', 'COOLING_TOWER', 'CHILLED_WATER_PUMP', 'SENSOR']),
  manufacturer: z.string().optional(),
  model: z.string().optional(),
  serialNumber: z.string().optional(),
  buildingName: z.string().optional(),
  location: z.string().optional(),
  floor: z.coerce.number().int().min(1).max(100).default(3),
  zone: z.string().optional(),
  ratedCapacity: z.string().optional(),
  installationDate: z.string().optional(),
  warrantyExpiryDate: z.string().optional(),
  operatingStatus: z
    .enum(['RUNNING', 'STOPPED', 'MAINTENANCE', 'WARNING', 'FAULT'])
    .default('RUNNING'),
  assignedTechnicianId: z.string().optional(),
  description: z.string().optional(),
});

export const maintenanceAssetSchema = z.object({
  code: z.string().trim().min(1, 'Vui lòng nhập Mã thiết bị'),
  name: z.string().trim().min(1, 'Vui lòng nhập Tên thiết bị'),
  category: z.enum(['ELEVATOR', 'FIRE_SAFETY', 'GENERATOR', 'WATER_PUMP', 'HVAC', 'OTHER']),
  buildingId: z.string().optional(),
  location: z.string().optional(),
  serialNumber: z.string().optional(),
  status: z.enum(['ACTIVE', 'MAINTENANCE', 'RETIRED']),
  installedDate: z.string().optional(),
  note: z.string().optional(),
});

export const maintenanceScheduleSchema = z.object({
  assetId: z.string().min(1, 'Vui lòng chọn thiết bị'),
  title: z.string().trim().min(1, 'Vui lòng nhập Tiêu đề lịch bảo trì'),
  frequencyDays: z.coerce
    .number()
    .int('Chu kỳ phải là số nguyên')
    .min(1, 'Chu kỳ bảo trì phải lớn hơn hoặc bằng 1 ngày'),
  nextDueDate: z.string().min(1, 'Vui lòng chọn Ngày kế tiếp'),
  assignedTechnicianId: z.string().optional(),
  description: z.string().optional(),
  active: z.boolean().default(true),
});

export const maintenanceLogSchema = z.object({
  assetId: z.string().min(1, 'Vui lòng chọn thiết bị'),
  scheduleId: z.string().optional(),
  scheduleTitle: z.string().optional(),
  result: z.enum(['COMPLETED', 'ISSUE_FOUND', 'NEED_FOLLOW_UP', 'FAILED']),
  cost: z.coerce.number().min(0, 'Chi phí không được âm').default(0),
  summary: z.string().trim().min(1, 'Vui lòng nhập Nội dung thực hiện & ghi chú kỹ thuật'),
});

const DEMO_PASSWORD = String(import.meta.env.VITE_DEMO_PASSWORD || "1");

/**
 * Immutable default demo accounts displayed on the Login page.
 * Must always match Backend seeded demo users & roles; never filtered or mutated by auth state.
 */
export const DEMO_ACCOUNTS = Object.freeze([
  Object.freeze({
    username: "admin",
    email: "admin@buildingcare.vn",
    password: DEMO_PASSWORD,
    role: "ADMIN",
    roleLabel: "Quản trị viên",
    fullName: "Nguyễn Quản Trị",
  }),
  Object.freeze({
    username: "manager",
    email: "manager@buildingcare.vn",
    password: DEMO_PASSWORD,
    role: "MANAGER",
    roleLabel: "Ban quản lý",
    fullName: "Trần Ban Quản Lý",
  }),
  Object.freeze({
    username: "accountant",
    email: "accountant@buildingcare.vn",
    password: DEMO_PASSWORD,
    role: "ACCOUNTANT",
    roleLabel: "Kế toán",
    fullName: "Lê Kế Toán",
  }),
  Object.freeze({
    username: "tech1",
    email: "tech1@buildingcare.vn",
    password: DEMO_PASSWORD,
    role: "TECHNICIAN",
    roleLabel: "Kỹ thuật viên",
    fullName: "Phạm Kỹ Thuật",
  }),
  Object.freeze({
    username: "resident1",
    email: "resident1@buildingcare.vn",
    password: DEMO_PASSWORD,
    role: "RESIDENT",
    roleLabel: "Cư dân",
    fullName: "Nguyễn Văn An",
  }),
]);

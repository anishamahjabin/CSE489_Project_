// Demo content for the emulator seed. The phone-only mode creates the same accounts
// on the device (app/.../data/repository/local/LocalDemoData.kt).

/** Every demo account uses this password. Emulator / on-device demo data only. */
export const DEMO_PASSWORD = 'campus123';

export const ACCOUNTS = [
  {
    key: 'admin', email: 'admin@campus.edu', name: 'Campus Admin', role: 'admin',
    studentId: 'STAFF-0001', department: 'Computer Science & Engineering',
  },
  {
    key: 'student1', email: 'student1@campus.edu', name: 'Nadia Rahman', role: 'student',
    studentId: '22021-1-60-001', department: 'Computer Science & Engineering',
  },
  {
    key: 'student2', email: 'student2@campus.edu', name: 'Arif Hossain', role: 'student',
    studentId: '22021-1-60-002', department: 'Business Administration',
  },
];

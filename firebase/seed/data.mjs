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

/**
 * Six Lost & Found posts: two obvious lost/found matches (wallet, keys), one pending claim
 * (student2 claims the keys student1 found) and one returned item. Owners are account keys.
 * Same content as LocalDemoData.lostFoundPosts() in the app's phone-only mode.
 * top/bottom are the colours of the generated demo photo.
 */
export const LOST_FOUND_POSTS = [
  {
    id: 'demo-lf-wallet-lost', owner: 'student1', type: 'lost', title: 'Black leather wallet',
    description: 'Black leather wallet with my student ID card and a bus card inside. I think I left it on a table on the second floor of the library.',
    category: 'Wallet', locationName: 'Library', daysAgo: 2, hoursAgo: 30, top: '#37474F', bottom: '#102027',
  },
  {
    id: 'demo-lf-wallet-found', owner: 'student2', type: 'found', title: 'Black wallet found in the library',
    description: 'Found a black leather wallet on a reading table on the second floor of the library. It has a student ID card inside.',
    category: 'Wallet', locationName: 'Library', daysAgo: 1, hoursAgo: 20,
    proofQuestion: 'What name is on the ID card inside?', top: '#546E7A', bottom: '#29434E',
  },
  {
    id: 'demo-lf-keys-found', owner: 'student1', type: 'found', title: 'Keys with a red keychain',
    description: 'Found a set of three silver keys with a red keychain under a table in the cafeteria, near the drinks counter.',
    category: 'Keys', locationName: 'Cafeteria', daysAgo: 0, hoursAgo: 5,
    proofQuestion: 'What shape is the keychain?', status: 'claim_pending', top: '#E53935', bottom: '#8E0000',
    claim: { by: 'student2', answer: 'It is a small red heart' },
  },
  {
    id: 'demo-lf-keys-lost', owner: 'student2', type: 'lost', title: 'Lost my keys (red keychain)',
    description: 'Three silver keys on a red keychain. Lost them at lunch in the cafeteria yesterday.',
    category: 'Keys', locationName: 'Cafeteria', daysAgo: 1, hoursAgo: 18, top: '#EF5350', bottom: '#B61827',
  },
  {
    id: 'demo-lf-calculator', owner: 'student2', type: 'found', title: 'Scientific calculator',
    description: 'Found a scientific calculator left on a desk in the study area after the evening session.',
    category: 'Electronics', locationName: 'Study Area', daysAgo: 3, hoursAgo: 70,
    proofQuestion: 'What is written on the back of it?', top: '#1E88E5', bottom: '#005CB2',
  },
  {
    id: 'demo-lf-hoodie', owner: 'student1', type: 'lost', title: 'Grey hoodie',
    description: 'Plain grey hoodie, size M, left on a seat in the auditorium after the seminar. Already found, thanks!',
    category: 'Clothing', locationName: 'Auditorium', daysAgo: 5, hoursAgo: 120, status: 'returned',
    top: '#9E9E9E', bottom: '#616161',
  },
];

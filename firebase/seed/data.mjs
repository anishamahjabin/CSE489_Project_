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
  // The account to suspend in the admin demo (and the target of the seeded user report).
  {
    key: 'student3', email: 'student3@campus.edu', name: 'Tanvir Ahmed', role: 'student',
    studentId: '22021-1-60-003', department: 'Electrical & Electronic Engineering',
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

/**
 * Six Marketplace listings: one reserved, and one SOLD by student2 to student1 that student1
 * can rate (the "ready to rate" demo). Sellers/buyers are account keys. Same content as
 * LocalDemoData.listings() in the app's phone-only mode.
 */
export const LISTINGS = [
  {
    id: 'demo-listing-calculus', seller: 'student1', title: 'Calculus textbook, 8th edition',
    description: 'Used for one semester. A few pencil notes in the first chapters, no torn pages.',
    priceBdt: 650, negotiable: true, condition: 'good', category: 'Books', meetupSpots: ['Library', 'Study Area'],
    hoursAgo: 3, top: '#5C6BC0', bottom: '#26418F',
  },
  {
    id: 'demo-listing-lamp', seller: 'student2', title: 'LED desk lamp with USB port',
    description: 'Three brightness levels and a USB port for charging your phone. Works perfectly.',
    priceBdt: 900, negotiable: false, condition: 'like_new', category: 'Electronics', meetupSpots: ['Main Gate', 'Reception Lobby'],
    hoursAgo: 8, top: '#FFB300', bottom: '#C68400',
  },
  {
    id: 'demo-listing-chair', seller: 'student2', title: 'Study chair',
    description: 'Comfortable chair with adjustable height. Moving out, so it has to go this week.',
    priceBdt: 2500, negotiable: true, condition: 'good', category: 'Furniture', meetupSpots: ['Main Gate'],
    hoursAgo: 26, top: '#8D6E63', bottom: '#5F4339',
  },
  {
    id: 'demo-listing-hoodie', seller: 'student1', title: 'Campus hoodie, size L',
    description: 'Never worn, still has the tag. Bought the wrong size at the club fair.',
    priceBdt: 800, negotiable: false, condition: 'new', category: 'Clothing', meetupSpots: ['Cafeteria'],
    hoursAgo: 30, status: 'reserved', top: '#26A69A', bottom: '#00766C',
  },
  {
    id: 'demo-listing-calculator', seller: 'student1', title: 'Scientific calculator',
    description: 'Allowed in exams. Comes with its hard cover and a new battery.',
    priceBdt: 1800, negotiable: true, condition: 'like_new', category: 'Electronics', meetupSpots: ['Library'],
    hoursAgo: 50, top: '#42A5F5', bottom: '#0077C2',
  },
  {
    id: 'demo-listing-notes', seller: 'student2', title: 'Organic chemistry notes',
    description: 'Complete handwritten notes for the whole course, with solved past papers.',
    priceBdt: 300, negotiable: false, condition: 'fair', category: 'Stationery', meetupSpots: ['Library'],
    hoursAgo: 72, status: 'sold', soldTo: 'student1', top: '#AB47BC', bottom: '#790E8B',
  },
];

/**
 * Three demo conversations between student1 (Nadia) and student2 (Arif). requester = the
 * student who asked about the item; the other participant is its seller/owner. One has an
 * ACCEPTED meetup card; Nadia has unread messages in two of them. Times are relative to now
 * (meetup: tomorrow at 15:00). Same content as LocalDemoData.chats() in the phone-only mode.
 */
export const CHATS = [
  {
    // The sold chemistry notes (Nadia bought them and can rate Arif).
    contextType: 'listing', contextId: 'demo-listing-notes', requester: 'student1', unread: { student1: 0, student2: 0 },
    messages: [
      { from: 'student1', hoursAgo: 74, text: 'Hi Arif! Are the organic chemistry notes still available?' },
      { from: 'student2', hoursAgo: 73.5, text: 'Yes, they are. They include all the solved past papers.' },
      { from: 'student1', hoursAgo: 73, text: 'Great, I will take them. Can we meet at the Library tomorrow?' },
      { from: 'student2', hoursAgo: 72.5, text: 'Sure, see you there.' },
    ],
  },
  {
    // The desk lamp: an accepted meetup at the Main Gate.
    contextType: 'listing', contextId: 'demo-listing-lamp', requester: 'student1', unread: { student1: 1, student2: 0 },
    messages: [
      { from: 'student1', hoursAgo: 5, text: 'Hi! Does the lamp come with its charging cable?' },
      { from: 'student2', hoursAgo: 4.5, text: 'Yes, the cable is included and it works perfectly.' },
      { from: 'student1', hoursAgo: 4, meetup: { location: 'Main Gate', tomorrowAtHour: 15, status: 'accepted' } },
      { from: 'student2', hoursAgo: 3.5, text: 'Accepted. See you at the Main Gate!' },
    ],
  },
  {
    // Arif claimed the keys Nadia found.
    contextType: 'lostFound', contextId: 'demo-lf-keys-found', requester: 'student2', unread: { student1: 1, student2: 0 },
    messages: [
      { from: 'student2', hoursAgo: 1, text: 'Hi Nadia, I think these are my keys. The keychain is a small red heart.' },
    ],
  },
];

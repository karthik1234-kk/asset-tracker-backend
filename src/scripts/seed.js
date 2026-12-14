// Optional: creates a demo admin, a demo user and sample assets.  Run: npm run seed
require('dotenv').config();
const mongoose = require('mongoose');
const bcrypt = require('bcryptjs');
const User = require('../models/User');
const Asset = require('../models/Asset');

(async () => {
  await mongoose.connect(process.env.MONGO_URI);
  const mk = async (name, email, password, role) =>
    (await User.findOne({ email })) || User.create({ name, email, password: await bcrypt.hash(password, 10), role });
  await mk('Admin', 'admin@example.com', 'Admin@123', 'ADMIN');
  await mk('Demo User', 'user@example.com', 'User@123', 'USER');
  if ((await Asset.countDocuments()) === 0)
    await Asset.insertMany([
      { name: 'Dell Latitude 5440', type: 'Laptop' },
      { name: 'MacBook Pro 14', type: 'Laptop' },
      { name: 'Logitech MX Master 3', type: 'Mouse' },
      { name: 'Dell 24" Monitor', type: 'Monitor' },
      { name: 'iPhone 13 (Test Device)', type: 'Mobile' },
    ]);
  console.log('Seeded: admin@example.com / Admin@123 , user@example.com / User@123');
  await mongoose.disconnect();
})();

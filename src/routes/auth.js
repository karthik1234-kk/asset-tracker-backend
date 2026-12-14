const router = require('express').Router();
const bcrypt = require('bcryptjs');
const jwt = require('jsonwebtoken');
const User = require('../models/User');
const { protect } = require('../middleware/auth');
const { wrap, httpError } = require('../utils/http');

const sign = (u) =>
  jwt.sign({ id: u._id, role: u.role }, process.env.JWT_SECRET, { expiresIn: process.env.JWT_EXPIRES_IN || '1d' });
const payload = (u) => ({ token: sign(u), user: { id: u._id, name: u.name, email: u.email, role: u.role } });

router.post('/register', wrap(async (req, res) => {
  const { name, email, password, role = 'USER', adminCode } = req.body;
  if (!name || !email || !password) throw httpError(400, 'name, email and password are required');
  if (password.length < 6) throw httpError(400, 'Password must be at least 6 characters');
  if (!['USER', 'ADMIN'].includes(role)) throw httpError(400, 'Invalid role');
  if (role === 'ADMIN' && (!process.env.ADMIN_CODE || adminCode !== process.env.ADMIN_CODE))
    throw httpError(403, 'Invalid admin registration code');
  if (await User.findOne({ email: email.toLowerCase() })) throw httpError(409, 'Email already registered');
  const user = await User.create({ name, email, password: await bcrypt.hash(password, 10), role });
  res.status(201).json(payload(user));
}));

router.post('/login', wrap(async (req, res) => {
  const { email, password } = req.body;
  if (!email || !password) throw httpError(400, 'email and password are required');
  const user = await User.findOne({ email: email.toLowerCase() });
  if (!user || !(await bcrypt.compare(password, user.password))) throw httpError(401, 'Invalid email or password');
  res.json(payload(user));
}));

router.get('/me', protect, (req, res) => res.json(req.user));

module.exports = router;

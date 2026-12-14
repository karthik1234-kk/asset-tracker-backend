const router = require('express').Router();
const User = require('../models/User');
const { protect, authorize } = require('../middleware/auth');
const { wrap } = require('../utils/http');

// Admin: list normal users (used for the assign dropdown)
router.get('/', protect, authorize('ADMIN'), wrap(async (req, res) => {
  res.json(await User.find({ role: 'USER' }).select('name email role').sort({ name: 1 }));
}));

module.exports = router;

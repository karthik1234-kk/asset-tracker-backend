const jwt = require('jsonwebtoken');
const User = require('../models/User');
const { wrap, httpError } = require('../utils/http');

// Verifies the JWT and loads the user from the database
exports.protect = wrap(async (req, res, next) => {
  const header = req.headers.authorization || '';
  if (!header.startsWith('Bearer ')) throw httpError(401, 'Authentication required');
  let payload;
  try {
    payload = jwt.verify(header.split(' ')[1], process.env.JWT_SECRET);
  } catch {
    throw httpError(401, 'Invalid or expired token');
  }
  const user = await User.findById(payload.id).select('-password');
  if (!user) throw httpError(401, 'User no longer exists');
  req.user = user;
  next();
});

// Role based access control
exports.authorize = (...roles) => (req, res, next) =>
  roles.includes(req.user.role) ? next() : next(httpError(403, `Access denied: ${roles.join('/')} only`));

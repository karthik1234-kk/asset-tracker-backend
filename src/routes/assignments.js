const router = require('express').Router();
const Asset = require('../models/Asset');
const User = require('../models/User');
const Assignment = require('../models/Assignment');
const { protect, authorize } = require('../middleware/auth');
const { wrap, httpError } = require('../utils/http');

router.use(protect);

const populated = (q) => q.populate('asset', 'name type status').populate('user', 'name email');
const fresh = (id) => populated(Assignment.findById(id));

// Turns a pending REQUESTED record into an ASSIGNED one (atomic on the asset status)
async function approve(assignment, adminId) {
  const locked = await Asset.findOneAndUpdate({ _id: assignment.asset, status: 'REQUESTED' }, { status: 'ASSIGNED' });
  if (!locked) throw httpError(409, 'Asset is no longer in REQUESTED state');
  assignment.status = 'ASSIGNED';
  assignment.assignedAt = new Date();
  assignment.assignedBy = adminId;
  await assignment.save();
  return fresh(assignment._id);
}

// Closes an open assignment and frees the asset
async function close(assignment, status, assetFrom) {
  assignment.status = status;
  assignment.active = false;
  if (status !== 'REJECTED') assignment.returnedAt = new Date();
  await assignment.save();
  await Asset.updateOne({ _id: assignment.asset, status: assetFrom }, { status: 'AVAILABLE' });
  return fresh(assignment._id);
}

// ---------- reads ----------
router.get('/', authorize('ADMIN'), wrap(async (req, res) => {
  const filter = req.query.status ? { status: req.query.status.toUpperCase() } : {};
  res.json(await populated(Assignment.find(filter).sort({ createdAt: -1 })));
}));

router.get('/my', authorize('USER'), wrap(async (req, res) => {
  res.json(await populated(Assignment.find({ user: req.user._id }).sort({ createdAt: -1 })));
}));

// ---------- USER actions ----------
router.post('/request', authorize('USER'), wrap(async (req, res) => {
  const { assetId } = req.body;
  // Atomic: only an AVAILABLE asset can flip to REQUESTED (no double requests)
  const asset = await Asset.findOneAndUpdate({ _id: assetId, status: 'AVAILABLE' }, { status: 'REQUESTED' }, { new: true });
  if (!asset) {
    const existing = await Asset.findById(assetId);
    if (!existing) throw httpError(404, 'Asset not found');
    throw httpError(409, `Asset is not available (current status: ${existing.status})`);
  }
  const a = await Assignment.create({ asset: asset._id, user: req.user._id, status: 'REQUESTED' });
  res.status(201).json(await fresh(a._id));
}));

router.patch('/:id/return', authorize('USER'), wrap(async (req, res) => {
  const a = await Assignment.findById(req.params.id);
  if (!a || String(a.user) !== String(req.user._id)) throw httpError(404, 'Assignment not found');
  if (a.status !== 'ASSIGNED') throw httpError(409, `Only an ASSIGNED asset can be returned (current: ${a.status})`);
  res.json(await close(a, 'RETURNED', 'ASSIGNED'));
}));

// ---------- ADMIN actions ----------
router.post('/assign', authorize('ADMIN'), wrap(async (req, res) => {
  const { assetId, userId } = req.body;
  const user = await User.findOne({ _id: userId, role: 'USER' });
  if (!user) throw httpError(404, 'User not found');
  const asset = await Asset.findById(assetId);
  if (!asset) throw httpError(404, 'Asset not found');

  // CRITICAL BUSINESS RULE: an asset must be returned before it can be reassigned
  if (asset.status === 'ASSIGNED') throw httpError(409, 'Asset is not yet returned and cannot be reassigned');
  if (asset.status === 'MAINTENANCE') throw httpError(409, 'Asset is under maintenance');

  if (asset.status === 'REQUESTED') {
    const pending = await Assignment.findOne({ asset: asset._id, status: 'REQUESTED' });
    if (pending && String(pending.user) !== String(userId))
      throw httpError(409, 'Asset has a pending request from another user. Approve or reject it first');
    if (pending) return res.json(await approve(pending, req.user._id));
  }

  const locked = await Asset.findOneAndUpdate({ _id: asset._id, status: 'AVAILABLE' }, { status: 'ASSIGNED' });
  if (!locked) throw httpError(409, 'Asset state changed, please retry');
  const a = await Assignment.create({
    asset: asset._id, user: user._id, status: 'ASSIGNED', assignedAt: new Date(), assignedBy: req.user._id,
  });
  res.status(201).json(await fresh(a._id));
}));

router.patch('/:id/approve', authorize('ADMIN'), wrap(async (req, res) => {
  const a = await Assignment.findById(req.params.id);
  if (!a) throw httpError(404, 'Request not found');
  if (a.status !== 'REQUESTED') throw httpError(409, `Only a REQUESTED record can be approved (current: ${a.status})`);
  res.json(await approve(a, req.user._id));
}));

router.patch('/:id/reject', authorize('ADMIN'), wrap(async (req, res) => {
  const a = await Assignment.findById(req.params.id);
  if (!a) throw httpError(404, 'Request not found');
  if (a.status !== 'REQUESTED') throw httpError(409, `Only a REQUESTED record can be rejected (current: ${a.status})`);
  res.json(await close(a, 'REJECTED', 'REQUESTED'));
}));

router.patch('/:id/unassign', authorize('ADMIN'), wrap(async (req, res) => {
  const a = await Assignment.findById(req.params.id);
  if (!a) throw httpError(404, 'Assignment not found');
  if (a.status !== 'ASSIGNED') throw httpError(409, `Only an ASSIGNED record can be unassigned (current: ${a.status})`);
  res.json(await close(a, 'UNASSIGNED', 'ASSIGNED'));
}));

module.exports = router;

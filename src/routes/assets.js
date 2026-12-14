const router = require('express').Router();
const Asset = require('../models/Asset');
const Assignment = require('../models/Assignment');
const { protect, authorize } = require('../middleware/auth');
const { wrap, httpError } = require('../utils/http');

router.use(protect);

// List assets with live availability + current assignment status (always read from the DB)
router.get('/', wrap(async (req, res) => {
  const filter = req.query.status ? { status: req.query.status.toUpperCase() } : {};
  const assets = await Asset.find(filter).sort({ createdAt: -1 }).lean();
  const open = await Assignment.find({ asset: { $in: assets.map((a) => a._id) }, active: true })
    .populate('user', 'name email')
    .lean();
  const byAsset = Object.fromEntries(open.map((o) => [String(o.asset), o]));
  const isAdmin = req.user.role === 'ADMIN';

  res.json(
    assets.map((a) => {
      const o = byAsset[String(a._id)];
      const out = { ...a, assignmentId: o?._id || null, mine: !!o && String(o.user._id) === String(req.user._id) };
      if (isAdmin && o) out.holder = { id: o.user._id, name: o.user.name, email: o.user.email, state: o.status };
      return out;
    })
  );
}));

router.post('/', authorize('ADMIN'), wrap(async (req, res) => {
  const { name, type, status = 'AVAILABLE' } = req.body;
  if (!['AVAILABLE', 'MAINTENANCE'].includes(status)) throw httpError(400, 'New asset status must be AVAILABLE or MAINTENANCE');
  res.status(201).json(await Asset.create({ name, type, status }));
}));

router.put('/:id', authorize('ADMIN'), wrap(async (req, res) => {
  const asset = await Asset.findById(req.params.id);
  if (!asset) throw httpError(404, 'Asset not found');
  const { name, type, status } = req.body;
  if (status && status !== asset.status) {
    if (!['AVAILABLE', 'MAINTENANCE'].includes(status) || !['AVAILABLE', 'MAINTENANCE'].includes(asset.status))
      throw httpError(409, 'Status of a requested/assigned asset changes only via request, assign, return or unassign');
    asset.status = status;
  }
  if (name) asset.name = name;
  if (type) asset.type = type;
  await asset.save();
  res.json(asset);
}));

router.delete('/:id', authorize('ADMIN'), wrap(async (req, res) => {
  const asset = await Asset.findById(req.params.id);
  if (!asset) throw httpError(404, 'Asset not found');
  if (['REQUESTED', 'ASSIGNED'].includes(asset.status)) throw httpError(409, 'Cannot delete an asset that is requested or assigned');
  await Assignment.deleteMany({ asset: asset._id });
  await asset.deleteOne();
  res.json({ message: 'Asset deleted' });
}));

module.exports = router;

const mongoose = require('mongoose');

const assignmentSchema = new mongoose.Schema(
  {
    asset: { type: mongoose.Schema.Types.ObjectId, ref: 'Asset', required: true },
    user: { type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true },
    status: {
      type: String,
      enum: ['REQUESTED', 'ASSIGNED', 'RETURNED', 'REJECTED', 'UNASSIGNED'],
      default: 'REQUESTED',
    },
    // true while REQUESTED or ASSIGNED. Combined with the unique partial index below, the
    // DATABASE itself guarantees an asset can never have two open records at once.
    active: { type: Boolean, default: true },
    assignedBy: { type: mongoose.Schema.Types.ObjectId, ref: 'User' },
    assignedAt: Date,
    returnedAt: Date,
  },
  { timestamps: true }
);

assignmentSchema.index({ asset: 1 }, { unique: true, partialFilterExpression: { active: true } });

module.exports = mongoose.model('Assignment', assignmentSchema);

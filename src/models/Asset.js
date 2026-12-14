const mongoose = require('mongoose');

// AVAILABLE -> REQUESTED -> ASSIGNED -> (returned) AVAILABLE ; MAINTENANCE = not lendable
const assetSchema = new mongoose.Schema(
  {
    name: { type: String, required: [true, 'Asset name is required'], trim: true },
    type: { type: String, required: [true, 'Asset type is required'], trim: true },
    status: { type: String, enum: ['AVAILABLE', 'REQUESTED', 'ASSIGNED', 'MAINTENANCE'], default: 'AVAILABLE' },
  },
  { timestamps: true }
);

module.exports = mongoose.model('Asset', assetSchema);

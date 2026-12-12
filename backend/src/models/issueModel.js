const mongoose = require('mongoose');

const issueSchema = new mongoose.Schema(
  {
    project: { type: mongoose.Schema.Types.ObjectId, ref: 'Project', required: true },
    title: { type: String, required: true, trim: true },
    description: { type: String, default: '', trim: true },
    status: { type: String, enum: ['open', 'in_progress', 'closed'], default: 'open' },
  },
  { timestamps: true },
);

module.exports = mongoose.model('Issue', issueSchema);

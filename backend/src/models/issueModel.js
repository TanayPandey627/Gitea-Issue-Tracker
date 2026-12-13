const mongoose = require('mongoose');

const issueSchema = new mongoose.Schema(
  {
    project: { type: mongoose.Schema.Types.ObjectId, ref: 'Project' },
    repositoryOwner: { type: String, required: true, trim: true },
    repositoryName: { type: String, required: true, trim: true },
    issueNumber: { type: Number, required: true, min: 1 },
    title: { type: String, required: true, trim: true },
    description: { type: String, default: '', trim: true },
    status: { type: String, enum: ['open', 'in_progress', 'closed'], default: 'open' },
    url: { type: String, default: '' },
    labels: { type: [String], default: [] },
    milestone: { type: String, default: '' },
    triageStatus: { type: String, enum: ['pending', 'completed', 'failed', 'skipped'], default: 'pending' },
    triageReason: { type: String, default: '' },
    giteaUpdatedAt: { type: Date, default: null },
  },
  { timestamps: true },
);

issueSchema.index({ repositoryOwner: 1, repositoryName: 1, issueNumber: 1 }, { unique: true });

module.exports = mongoose.model('Issue', issueSchema);

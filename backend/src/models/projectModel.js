const mongoose = require('mongoose');
const projectSchema = require('./projectSchema');

const Project = mongoose.models.Project || mongoose.model('Project', projectSchema);

function list() { return Project.find().sort({ _id: -1 }).lean(); }

function findById(id) {
  if (!mongoose.isValidObjectId(id)) return null;
  return Project.findById(id).lean();
}

function create(input) { return Project.create(input); }

function update(id, input) {
  if (!mongoose.isValidObjectId(id)) return null;
  return Project.findByIdAndUpdate(id, input, { new: true, runValidators: true }).lean();
}

function remove(id) {
  if (!mongoose.isValidObjectId(id)) return null;
  return Project.findByIdAndDelete(id).lean();
}

module.exports = { list, findById, create, update, remove };

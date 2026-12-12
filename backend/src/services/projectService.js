const projectModel = require('../models/projectModel');

function listProjects() {
  return projectModel.list();
}

async function getProject(id) {
  return projectModel.findById(id);
}

async function createProject(input) {
  if (!input.name || typeof input.name !== 'string' || !input.name.trim()) {
    const error = new Error('Project name is required.');
    error.status = 400;
    throw error;
  }
  return projectModel.create({ name: input.name.trim(), description: input.description || '' });
}

async function updateProject(id, input) {
  const existing = await projectModel.findById(id);
  if (!existing) return null;
  if (!input.name || typeof input.name !== 'string' || !input.name.trim()) {
    const error = new Error('Project name is required.');
    error.status = 400;
    throw error;
  }
  return projectModel.update(id, { name: input.name.trim(), description: input.description || '' });
}

async function deleteProject(id) {
  return projectModel.remove(id);
}

module.exports = { listProjects, getProject, createProject, updateProject, deleteProject };

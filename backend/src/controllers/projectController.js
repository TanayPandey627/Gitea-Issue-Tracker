const projectService = require('../services/projectService');

async function list(req, res, next) {
  try {
    res.json(await projectService.listProjects());
  } catch (error) {
    next(error);
  }
}

async function get(req, res, next) {
  try {
    const project = await projectService.getProject(req.params.id);
    if (!project) return res.status(404).json({ error: 'Project not found.' });
    return res.json(project);
  } catch (error) {
    return next(error);
  }
}

async function create(req, res, next) {
  try {
    res.status(201).json(await projectService.createProject(req.body));
  } catch (error) {
    next(error);
  }
}

async function update(req, res, next) {
  try {
    const project = await projectService.updateProject(req.params.id, req.body);
    if (!project) return res.status(404).json({ error: 'Project not found.' });
    return res.json(project);
  } catch (error) {
    return next(error);
  }
}

async function remove(req, res, next) {
  try {
    if (!(await projectService.deleteProject(req.params.id))) {
      return res.status(404).json({ error: 'Project not found.' });
    }
    return res.status(204).end();
  } catch (error) {
    return next(error);
  }
}

module.exports = { list, get, create, update, remove };

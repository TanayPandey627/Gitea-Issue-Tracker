const express = require('express');
const mongoose = require('mongoose');
const router = express.Router();

router.get('/', (req, res) => res.json({
  status: mongoose.connection.readyState === 1 ? 'ok' : 'unavailable',
  database: mongoose.connection.readyState === 1 ? 'connected' : 'disconnected',
}));

module.exports = router;

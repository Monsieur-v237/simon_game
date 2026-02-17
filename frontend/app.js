// MQTT Configuration and Connection
let mqttMessagePrefix = 'group-38/';
let mqttClient = null;
let gameId = 'game-12345'; // Example game ID will be set dynamically

// Set to track unique controller IDs
const connectedControllers = new Set();

// Initialize MQTT connection
function initializeMQTT() {
  console.log('🔍 Initializing MQTT connection...');

  // Check environment variables
  const brokerUrl = 'iti-mqtt.mni.thm.de';
  const brokerPort = '9001';
  const username = 'group-38';
  const password = 'S4k#sL8yNp1X';

  console.log(`🔗 Connecting to MQTT broker: ws://${brokerUrl}:${brokerPort}`);

  try {
    mqttClient = mqtt.connect(`ws://${brokerUrl}:${brokerPort}`, {
      username: username,
      password: password,
      connectTimeout: 5000,
      reconnectPeriod: 1000,
      keepalive: 60
    });

    setupMQTTEventHandlers();

  } catch (error) {
    console.error('❌ Error creating MQTT client:', error);
  }
}

// Setup MQTT event handlers
function setupMQTTEventHandlers() {
  mqttClient.on('connect', () => {
    console.log('✅ Connected to MQTT broker');

    // Subscribe to web-controller topic
    mqttClient.subscribe('web-controller', err => {
      if (err) {
        console.error('❌ Subscribe Error:', err);
      } else {
        console.log('✅ Subscribed to web-controller topic');
      }
    });

    // Also subscribe to the prefixed topic if needed
    mqttClient.subscribe(mqttMessagePrefix + 'web-controller', err => {
      if (err) {
        console.error('❌ Subscribe Error (prefixed):', err);
      } else {
        console.log('✅ Subscribed to prefixed web-controller topic');
      }
    });

    // Subscribe to player status updates
    mqttClient.subscribe(mqttMessagePrefix + 'simon/game/player/status', err => {
      if (err) {
        console.error('❌ Subscribe Error for player status:', err);
      } else {
        console.log('✅ Subscribed to player status updates');
      }
    });

    // Subscribe to player elimination messages
    mqttClient.subscribe(mqttMessagePrefix + 'simon/game/player/eliminated', err => {
      if (err) {
        console.error('❌ Subscribe Error for player elimination:', err);
      } else {
        console.log('✅ Subscribed to player elimination messages');
      }
    });

    // Subscribe to scores updates
    mqttClient.subscribe(mqttMessagePrefix + 'simon/game/scores/updated', err => {
      if (err) {
        console.error('❌ Subscribe Error for scores updates:', err);
      } else {
        console.log('✅ Subscribed to scores updates');
      }
    });

    // Subscribe to game over messages
    mqttClient.subscribe(mqttMessagePrefix + 'simon/game/over', err => {
      if (err) {
        console.error('❌ Subscribe Error for game over:', err);
      } else {
        console.log('✅ Subscribed to game over messages');
      }
    });
  });

  mqttClient.on('message', (topic, message) => {
    console.log(`📥 MQTT Message received [${topic}]:`, message.toString());
    handleMQTTMessage(topic, message);
  });

  mqttClient.on('error', (error) => {
    console.error('❌ MQTT Connection Error:', error);
  });

  mqttClient.on('disconnect', () => {
    console.warn('⚠️ MQTT disconnected');
  });

  mqttClient.on('reconnect', () => {
    console.log('🔄 MQTT reconnecting...');
  });
}

// Handle incoming MQTT messages
function handleMQTTMessage(topic, message) {
  try {
    // Check if message is about web-controller
    if (topic === 'web-controller' || topic === mqttMessagePrefix + 'web-controller') {
      const data = JSON.parse(message.toString());

      if (data.controllerId && data.action === 'connected') {
        addControllerToSelect(data.controllerId);
        console.log(`🎮 New controller connected: ${data.controllerId}`);
      }
    }

    // Handle player status updates
    if (topic === mqttMessagePrefix + 'simon/game/player/status') {
      const data = JSON.parse(message.toString());
      updatePlayerStatusInLobby(data);
    }

    // Handle player elimination messages
    if (topic === mqttMessagePrefix + 'simon/game/player/eliminated') {
      const data = JSON.parse(message.toString());
      handlePlayerElimination(data);
    }

    // Handle scores updates
    if (topic === mqttMessagePrefix + 'simon/game/scores/updated') {
      const data = JSON.parse(message.toString());
      handleScoresUpdate(data);
    }

    // Handle game over messages
    if (topic === mqttMessagePrefix + 'simon/game/over') {
      const data = JSON.parse(message.toString());
      handleGameOver(data);
    }
  } catch (error) {
    console.error('❌ Error parsing MQTT message:', error);
  }
}

// Add controller to select dynamically
function addControllerToSelect(controllerId) {
  // Check if controller already exists
  if (connectedControllers.has(controllerId)) {
    console.log(`⚠️ Controller ${controllerId} already exists in select`);
    return;
  }

  const controllerSelect = document.getElementById('controller-select');
  const option = document.createElement('option');

  // Set value as just the controller ID (for API requests)
  option.value = controllerId;
  // Display with "Controller-" prefix
  option.textContent = `Controller-${controllerId}`;

  // Add to select
  controllerSelect.appendChild(option);

  // Track this controller
  connectedControllers.add(controllerId);

  console.log(`✅ Added controller to select: Controller-${controllerId}`);
}

// Update player status in lobby table from MQTT message
function updatePlayerStatusInLobby(statusData) {
  console.log('🎮 Received player status update from MQTT:', statusData);

  if (!statusData.playerId || !statusData.status || !statusData.gameId) {
    console.error('❌ Invalid player status data received:', statusData);
    return;
  }

  // Find and update the player in local players array
  const playerIndex = players.findIndex(player => player.userId === statusData.playerId);
  if (playerIndex !== -1) {
    const oldStatus = players[playerIndex].status;
    players[playerIndex].status = statusData.status;

    console.log(`✅ Updated player ${statusData.playerId} status from ${oldStatus} to ${statusData.status} in lobby`);
    updateLobbyTable(); // Refresh the lobby display
  } else {
    console.warn(`⚠️ Player ${statusData.playerId} not found in lobby player list`);
  }
}

// Handle player elimination message
function handlePlayerElimination(eliminationData) {
  console.log('💀 Received player elimination message:', eliminationData);

  if (!eliminationData.gameId || !eliminationData.playerId || eliminationData.isPlayerEliminated === undefined) {
    console.error('❌ Invalid player elimination data received:', eliminationData);
    return;
  }

  // Find and update the player in local players array
  const playerIndex = players.findIndex(player => player.userId === eliminationData.playerId);
  if (playerIndex !== -1) {
    players[playerIndex].isEliminated = eliminationData.isPlayerEliminated;
    if (eliminationData.isPlayerEliminated) {
      players[playerIndex].status = 'ELIMINATED';
    }

    console.log(`💀 Player ${eliminationData.playerId} elimination status updated: ${eliminationData.isPlayerEliminated}`);
    updateLobbyTable(); // Refresh the lobby display
  } else {
    console.warn(`⚠️ Player ${eliminationData.playerId} not found in lobby player list for elimination`);
  }
}

// Handle scores update message
function handleScoresUpdate(scoresData) {
  console.log('🏆 Received scores update:', scoresData);

  if (!scoresData.gameId || !scoresData.scores || !Array.isArray(scoresData.scores)) {
    console.error('❌ Invalid scores data received:', scoresData);
    return;
  }

  // Update lobby player data with scores information
  scoresData.scores.forEach(score => {
    const playerIndex = players.findIndex(p => p.userId === score.playerId);
    if (playerIndex !== -1) {
      // Update player round and total time in lobby
      players[playerIndex].round = score.round;
      players[playerIndex].totalTime = millisecondsToMinSec(score.totalMoveTime);
      console.log(`🎯 Updated lobby player ${players[playerIndex].name}: Round ${score.round}, Time ${players[playerIndex].totalTime}`);
    }
  });

  // Refresh the lobby display with updated data
  updateLobbyTable();

  // Clear current highscore data
  highscoreData.length = 0;

  // Convert scores to highscore format
  scoresData.scores.forEach(score => {
    // Find username for this playerId
    const player = players.find(p => p.userId === score.playerId);
    const username = player ? player.name : `Player-${score.playerId}`;

    highscoreData.push({
      name: username,
      round: score.round,
      totalTime: millisecondsToMinSec(score.totalMoveTime),
      totalTimeMs: score.totalMoveTime // Keep original for sorting
    });
  });

  // Sort by round (descending) then by total time (ascending)
  highscoreData.sort((a, b) => {
    if (a.round !== b.round) {
      return b.round - a.round; // Higher rounds first
    }
    return a.totalTimeMs - b.totalTimeMs; // Lower times first within same round
  });

  // Add rank
  highscoreData.forEach((entry, index) => {
    entry.rank = index + 1;
  });

  console.log('🏆 Updated highscore table with new scores');
  populateHighscoreTable(); // Refresh the highscore display
}

// Handle game over message
function handleGameOver(gameOverData) {
  console.log('🏁 Received game over message:', gameOverData);

  if (!gameOverData.gameId || gameOverData.isGameOver === undefined) {
    console.error('❌ Invalid game over data received:', gameOverData);
    return;
  }

  if (gameOverData.isGameOver) {
    console.log('🏁 Game has ended!');
    showModal('The game has ended!', 'Game Over', 'info');

    // Reset start game button state
    const startBtn = document.getElementById('start-game-btn');
    startBtn.disabled = false;
    startBtn.textContent = 'Start Game';
    startBtn.classList.remove('loading', 'btn-disabled');

    // Optionally reset some game state or show final scores
    // You might want to automatically show the highscore modal here
    setTimeout(() => {
      highscoreModal.showModal();
    }, 2000);
  }
}

// Function to publish complete lobby update to MQTT
function publishLobbyUpdate(responseData) {
  if (!mqttClient || !mqttClient.connected) {
    console.warn('⚠️ MQTT client not connected, cannot publish lobby update message');
    return;
  }

  // Prepare all players data for MQTT
  const allPlayersData = players.map(player => ({
    playerId: player.userId,
    username: player.name,
    status: player.status,
    isEliminated: player.isEliminated || false,
    playerOrder: player.playerOrder,
    controllerId: player.controllerId
  }));

  const message = JSON.stringify({
    action: 'lobby_updated',
    gameId: responseData.gameId,
    players: allPlayersData,
    totalPlayers: players.length,
    timestamp: new Date().toISOString()
  });

  const topic = `${mqttMessagePrefix}simon/game/lobby/updated`;

  mqttClient.publish(topic, message, (error) => {
    if (error) {
      console.error('❌ Failed to publish lobby update message:', error);
    } else {
      console.log(`📤 Published lobby update with ${players.length} players to game ${responseData.gameId}`);
    }
  });
}

// Mock data for demonstration
let players = [];
let playerCounter = 0;

// Highscore data (now dynamic)
let highscoreData = [
  /*{ rank: 1, name: "Alice", round: 15, totalTime: "2:34" },
  { rank: 2, name: "Bob", round: 12, totalTime: "3:12" },
  { rank: 3, name: "Charlie", round: 10, totalTime: "2:58" },
  { rank: 4, name: "Diana", round: 9, totalTime: "4:22" },
  { rank: 5, name: "Eve", round: 8, totalTime: "3:45" }*/
];

// Utility function to convert milliseconds to min:sec:ms format
function millisecondsToMinSec(milliseconds) {
  const totalSeconds = Math.floor(milliseconds / 1000);
  const minutes = Math.floor(totalSeconds / 60);
  const seconds = totalSeconds % 60;
  const ms = Math.floor((milliseconds % 1000) / 10); // Show centiseconds (00-99)
  return `${minutes}:${seconds.toString().padStart(2, '0')}:${ms.toString().padStart(2, '0')}`;
}

// DOM elements
const loginForm = document.getElementById('login-form');
const registerBtn = document.getElementById('register-btn');
const registerModal = document.getElementById('register-modal');
const registerForm = document.getElementById('register-form');
const showHighscoreBtn = document.getElementById('show-highscore-btn');
const highscoreModal = document.getElementById('highscore-modal');
const startGameBtn = document.getElementById('start-game-btn');
const lobbyTableBody = document.getElementById('lobby-table-body');
const highscoreTableBody = document.getElementById('highscore-table-body');
const alertModal = document.getElementById('alert-modal');
const alertModalTitle = document.getElementById('alert-modal-title');
const alertModalMessage = document.getElementById('alert-modal-message');

// Initialize the application
document.addEventListener('DOMContentLoaded', function() {
  setupEventListeners();
  populateHighscoreTable();
  initializeMQTT(); // Initialize MQTT connection
});

// Event listeners setup
function setupEventListeners() {
  // Login form submission
  loginForm.addEventListener('submit', handleLoginSubmit);

  // Register button click
  registerBtn.addEventListener('click', () => {
    registerModal.showModal();
  });

  // Register form submission
  registerForm.addEventListener('submit', handleRegisterSubmit);

  // Show highscore button click
  showHighscoreBtn.addEventListener('click', () => {
    highscoreModal.showModal();
  });

  // Start game button click
  startGameBtn.addEventListener('click', handleStartGame);
}

// Ajouter une variable de contrôle pour éviter les soumissions multiples
let isSubmitting = false;

// Handle login form submission
async function handleLoginSubmit(event) {
  event.preventDefault();

  // Empêcher les soumissions multiples
  if (isSubmitting) {
    console.warn('⚠️ Request already in progress, ignoring duplicate submission');
    return;
  }
  
  isSubmitting = true;

  const username = document.getElementById('username').value.trim();
  const password = document.getElementById('password').value;
  let controllerId = document.getElementById('controller-select').value;

  // If controllerId starts with "Controller-", extract just the ID part
  // This handles both static options and dynamic MQTT-added options
  if (controllerId.startsWith('Controller-')) {
    controllerId = controllerId.substring('Controller-'.length);
  }

  console.log(`🎮 Using controller ID for API: ${controllerId}`);

  // Client-side validation
  if (!username || !password) {
    showModal('Please enter both username and password', 'Error', 'error');
    return;
  }

  // Check if username already exists in the Game Lobby
  const existingPlayer = players.find(player => player.name === username);
  if (existingPlayer) {
    showModal(`Player "${username}" is already in the lobby!`, 'Player Already Exists', 'warning');
    return;
  }

  // Get the submit button to show loading state
  const submitBtn = loginForm.querySelector('button[type="submit"]');
  const originalBtnText = submitBtn.textContent;

  try {
    // Show loading state
    submitBtn.disabled = true;
    submitBtn.textContent = 'Adding player...';
    submitBtn.classList.add('loading');

    // Prepare player data for API
    const playerData = {
      username: username,
      password: password,
      controllerId: controllerId
    };

    // Make API call to add player to lobby
    const result = await api.post('/api/games/addPlayer', playerData);

    if (result.error) {
      // Check if it's a 409 error (player already in game) - treat as success
      const errorMessage = result.error;
      if (result.status === 409 || errorMessage.includes('is already in game')) {
        console.log('✅ Player already in game (409), treating as success');

        // Extract player name, player ID and game ID from error message
        // Message format: "Sonny 2 with ID: 44a15e2b-b4fb-47aa-80e3-4c95adb58273 is already in game: a243f5d3-7af3-443f-9866-4613ea78c195"
        const matches = errorMessage.match(/^(.+?)\s+with ID:\s+(.+?)\s+is already in game:\s+(.+)$/);
        let extractedUsername = username;
        let extractedUserId = `existing-${Date.now()}`;
        let extractedGameId = gameId;

        if (matches && matches.length >= 4) {
          extractedUsername = matches[1].trim();
          extractedUserId = matches[2].trim();
          extractedGameId = matches[3].trim();
          console.log(`🔍 Extracted from 409 error - Username: ${extractedUsername}, UserId: ${extractedUserId}, GameId: ${extractedGameId}`);
        }

        // Update global gameId
        gameId = extractedGameId;

        // Create mock response data for 409 case
        const responseData = {
          username: extractedUsername,
          controllerId: controllerId,
          userId: extractedUserId, // Use extracted user ID
          gameId: extractedGameId,
          status: 'NOT_READY', // Default status
          playerOrder: players.length + 1,
          isEliminated: false
        };

        addPlayerToLobby(
          responseData.username,
          responseData.controllerId,
          responseData.userId,
          responseData.playerOrder,
          responseData.status,
          responseData.isEliminated,
          responseData
        );

        // Clear form
        loginForm.reset();

        // Show positive message for 409 case
        showNotification(`✅ ${extractedUsername} added to lobby.`, 'success');

      } else {
        // Handle other API errors normally
        showModal(result.error, 'Login Failed', 'error');
      }
    } else {
      // Success - add player to local list for UI update
      const responseData = JSON.parse(result.data);

        console.log('🔍 Full responseData:', responseData);
        console.log('🔍 Type of responseData:', typeof responseData);
        console.log('🔍 responseData.userId:', responseData.userId);
        console.log('🔍 Has userId property:', responseData.hasOwnProperty('userId'));



        gameId = responseData.gameId || gameId; // Update gameId if provided

      // Extract status from API response (default to 'waiting' if not provided)
      const playerStatus = responseData.status || 'NOT_READY';

      addPlayerToLobby(
        responseData.username || username, 
        responseData.controllerId || controllerId,
        responseData.userId,
        responseData.playerOrder,
        playerStatus,
        responseData.isEliminated || false,
        responseData
      );

      // Clear form
      loginForm.reset();

      // Show success message
      showNotification('Player added to lobby successfully!', 'success');
    }

  } catch (error) {
    // Handle unexpected errors
    console.error('Add player error:', error);
    showModal('An unexpected error occurred. Please try again.', 'Error', 'error');
  } finally {
    // Reset button state
    submitBtn.disabled = false;
    submitBtn.textContent = originalBtnText;
    submitBtn.classList.remove('loading');
    isSubmitting = false; // IMPORTANT: Reset the flag
  }
}

// Handle register form submission
async function handleRegisterSubmit(event) {
  event.preventDefault();

  const username = document.getElementById('register-username').value.trim();
  const email = document.getElementById('register-email').value.trim();
  const password = document.getElementById('register-password').value;
  const repeatPassword = document.getElementById('register-repeat-password').value;

  // Client-side validation
  if (!username || !email || !password || !repeatPassword) {
    showModal('Please fill all fields', 'Error', 'error');
    return;
  }

  // Check if passwords match
  if (password !== repeatPassword) {
    showModal('Passwords do not match', 'Error', 'error');
    return;
  }

  // Simple email validation
  const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
  if (!emailRegex.test(email)) {
    showModal('Please enter a valid email address', 'Error', 'error');
    return;
  }

  // Get the submit button to show loading state
  const submitBtn = registerForm.querySelector('button[type="submit"]');
  const originalBtnText = submitBtn.textContent;

  try {
    // Show loading state
    submitBtn.disabled = true;
    submitBtn.textContent = 'Creating account...';
    submitBtn.classList.add('loading');

    // Prepare registration data
    const registrationData = {
      username,
      email,
      password
    };

    // Make API call using the utility method
    const result = await api.post('/api/auth/register', registrationData);

    if (result.error) {
      // Handle registration error
      showModal(result.error, 'Registration Failed', 'error');
    } else {
      // Registration successful
      showNotification('Account created successfully!', 'success');

      // Close modal and clear form
      registerModal.close();
      registerForm.reset();
    }

  } catch (error) {
    // Handle unexpected errors
    console.error('Registration error:', error);
    showModal('An unexpected error occurred. Please try again.', 'Error', 'error');
  } finally {
    // Reset button state
    submitBtn.disabled = false;
    submitBtn.textContent = originalBtnText;
    submitBtn.classList.remove('loading');
  }
}

// Add player to lobby table
function addPlayerToLobby(username, controllerId, userId = null, playerOrder = null, status = 'waiting', isEliminated = false, responseData = null) {
  // Check if player already exists locally (prevent duplicates)
  const existingPlayer = players.find(player => 
    player.name === username || player.userId === userId
  );

  if (existingPlayer) {
    showModal('Player already in lobby!', 'Warning', 'warning');
    return;
  }

  playerCounter++;

  const player = {
    id: playerCounter,
    userId: userId || `local-${playerCounter}`,
    name: username,
    controllerId: controllerId,
    status: status,
    round: 0,
    totalTime: '0:00',
    playerOrder: playerOrder || playerCounter,
    isEliminated: isEliminated
  };

  players.push(player);
  updateLobbyTable();

  // Publish MQTT message about the complete lobby if responseData is available
  if (responseData) {
    publishLobbyUpdate(responseData);
  }
}

// Update lobby table display
function updateLobbyTable() {
  if (players.length === 0) {
    lobbyTableBody.innerHTML = '<tr><td colspan="6" class="text-center text-gray-500">No players in lobby</td></tr>';
    return;
  }

  lobbyTableBody.innerHTML = '';

  players.forEach((player, index) => {
    const row = document.createElement('tr');
    row.className = 'new-row';

    row.innerHTML = `
      <td>${index + 1}</td>
      <td class="font-semibold">${player.name}</td>
      <td><code class="bg-gray-100 px-2 py-1 rounded">${player.controllerId}</code></td>
      <td><span class="status-${player.status}">${formatPlayerStatus(player.status)}</span></td>
      <td>${player.round}</td>
      <td>${player.totalTime}</td>
    `;

    lobbyTableBody.appendChild(row);
  });
}

// Populate highscore table
function populateHighscoreTable() {
  highscoreTableBody.innerHTML = '';

  highscoreData.forEach(entry => {
    const row = document.createElement('tr');
    row.innerHTML = `
      <td class="font-bold">${entry.rank}</td>
      <td>${entry.name}</td>
      <td>${entry.round}</td>
      <td>${entry.totalTime}</td>
    `;
    highscoreTableBody.appendChild(row);
  });
}

// Handle start game
async function handleStartGame() {
  if (players.length === 0) {
    showModal('No players in lobby. Add players first!', 'Warning', 'warning');
    return;
  }

  // Check if all players are READY
  const notReadyPlayers = players.filter(player => 
    player.status.toUpperCase() !== 'READY' && player.status.toUpperCase() !== 'IN_GAME'
  );

  if (notReadyPlayers.length > 0) {
    const notReadyNames = notReadyPlayers.map(p => p.name).join(', ');
    showModal(
      `Cannot start game. The following players are not ready: ${notReadyNames}. Please wait for all players to be ready.`, 
      'Players Not Ready', 
      'warning'
    );
    return;
  }

  if (!gameId) {
    showModal('Game ID not available. Please try again.', 'Error', 'error');
    return;
  }

  // Get the start game button to show loading state
  const startBtn = document.getElementById('start-game-btn');
  const originalBtnText = startBtn.textContent;

  try {
    // Show loading state
    startBtn.disabled = true;
    startBtn.textContent = 'Starting game...';
    startBtn.classList.add('loading');

    // Make API call to start the game
    const result = await api.post(`/api/games/${gameId}/start`, {});

    if (result.error) {
      // Handle API error
      showModal(result.error, 'Failed to Start Game', 'error');
    } else {
      // Success - update player statuses to playing locally
      players.forEach(player => {
        player.status = 'PLAYING';
        player.round = 1;
      });

      updateLobbyTable();
      showNotification('Game started successfully!', 'success');

      // Publish MQTT message about game start
      publishGameStarted();

      // Disable the start button as game has begun
      startBtn.disabled = true;
      startBtn.textContent = 'Game in Progress';
      startBtn.classList.add('btn-disabled');
    }

  } catch (error) {
    // Handle unexpected errors
    console.error('Start game error:', error);
    showModal('An unexpected error occurred while starting the game. Please try again.', 'Error', 'error');
  } finally {
    // Reset button state only if there was an error
    if (!startBtn.classList.contains('btn-disabled')) {
      startBtn.disabled = false;
      startBtn.textContent = originalBtnText;
      startBtn.classList.remove('loading');
    }
  }
}

// Function to publish game started message to MQTT
function publishGameStarted() {
  if (!mqttClient || !mqttClient.connected) {
    console.warn('⚠️ MQTT client not connected, cannot publish game started message');
    return;
  }

  const message = JSON.stringify({
    action: 'game_started',
    gameId: gameId,
    players: players.map(player => ({
      playerId: player.userId,
      username: player.name,
      controllerId: player.controllerId,
      status: player.status
    })),
    timestamp: new Date().toISOString()
  });

  const topic = `${mqttMessagePrefix}simon/game/started`;

  mqttClient.publish(topic, message, (error) => {
    if (error) {
      console.error('❌ Failed to publish game started message:', error);
    } else {
      console.log(`📤 Published game started message to topic: ${topic}`);
    }
  });
}

// Simulate game progression for demo purposes
function simulateGameProgress() {
  let roundCounter = 1;

  const gameInterval = setInterval(() => {
    roundCounter++;

    players.forEach(player => {
      if (player.status === 'playing') {
        player.round = roundCounter;

        // Simulate random game times
        const minutes = Math.floor(Math.random() * 5);
        const seconds = Math.floor(Math.random() * 60);
        player.totalTime = `${minutes}:${seconds.toString().padStart(2, '0')}`;

        // Randomly finish some players
        if (Math.random() < 0.1) {
          player.status = 'finished';
        }
      }
    });

    updateLobbyTable();

    // Stop simulation when all players are finished or after 10 rounds
    const playingPlayers = players.filter(p => p.status === 'playing');
    if (playingPlayers.length === 0 || roundCounter >= 10) {
      clearInterval(gameInterval);
      showNotification('Game finished!', 'success');
    }
  }, 2000); // Update every 2 seconds
}

// Utility functions
function capitalizeFirst(str) {
  return str.charAt(0).toUpperCase() + str.slice(1);
}

function formatPlayerStatus(status) {
  switch (status.toUpperCase()) {
    case 'IN_GAME':
      return 'In Game';
    case 'NOT_READY':
      return 'Not Ready';
    case 'READY':
      return 'Ready';
    case 'WAITING':
      return 'Waiting';
    case 'PLAYING':
      return 'Playing';
    case 'FINISHED':
      return 'Finished';
    default:
      return capitalizeFirst(status.toLowerCase().replace('_', ' '));
  }
}

// Show modal instead of alert
function showModal(message, title = 'Alert', type = 'info') {
  alertModalTitle.textContent = title;
  alertModalMessage.textContent = message;

  // Add different styling based on type
  const modalBox = alertModal.querySelector('.modal-box');
  modalBox.className = 'modal-box';

  if (type === 'error') {
    modalBox.classList.add('border-l-4', 'border-error');
    alertModalTitle.className = 'font-bold text-lg mb-4 text-error';
  } else if (type === 'success') {
    modalBox.classList.add('border-l-4', 'border-success');
    alertModalTitle.className = 'font-bold text-lg mb-4 text-success';
  } else if (type === 'warning') {
    modalBox.classList.add('border-l-4', 'border-warning');
    alertModalTitle.className = 'font-bold text-lg mb-4 text-warning';
  } else {
    modalBox.classList.add('border-l-4', 'border-info');
    alertModalTitle.className = 'font-bold text-lg mb-4 text-info';
  }

  alertModal.showModal();
}

function showNotification(message, type = 'info') {
  // Create notification element
  const notification = document.createElement('div');
  notification.className = `alert alert-${type} fixed top-4 right-4 w-auto z-50 shadow-lg`;
  notification.style.animation = 'fadeIn 0.3s ease-out';
  notification.innerHTML = `
    <span>${message}</span>
  `;

  document.body.appendChild(notification);

  // Remove notification after 3 seconds
  setTimeout(() => {
    notification.style.animation = 'fadeOut 0.3s ease-out';
    setTimeout(() => {
      document.body.removeChild(notification);
    }, 300);
  }, 3000);
}

// Add fadeOut animation
const style = document.createElement('style');
style.textContent = `
  @keyframes fadeOut {
    from { opacity: 1; transform: translateX(0); }
    to { opacity: 0; transform: translateX(100%); }
  }
`;
document.head.appendChild(style);

// Debug function to show connected controllers
window.showConnectedControllers = () => {
  console.log('🎮 Connected Controllers:', Array.from(connectedControllers));
};

// Keyboard shortcuts
document.addEventListener('keydown', function(event) {
  // Press 'R' to open register modal
  if (event.key === 'r' || event.key === 'R') {
    if (event.target.tagName !== 'INPUT' && event.target.tagName !== 'TEXTAREA') {
      registerModal.showModal();
    }
  }

  // Press 'H' to show highscore
  if (event.key === 'h' || event.key === 'H') {
    if (event.target.tagName !== 'INPUT' && event.target.tagName !== 'TEXTAREA') {
      highscoreModal.showModal();
    }
  }

  // Press 'S' to start game
  if (event.key === 's' || event.key === 'S') {
    if (event.target.tagName !== 'INPUT' && event.target.tagName !== 'TEXTAREA') {
      handleStartGame();
    }
  }

  // Press 'C' to show connected controllers (debug)
  if (event.key === 'c' || event.key === 'C') {
    if (event.target.tagName !== 'INPUT' && event.target.tagName !== 'TEXTAREA') {
      window.showConnectedControllers();
    }
  }
});

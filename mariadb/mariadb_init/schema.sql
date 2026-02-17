--
-- Database: `simon_game`
--

-- --------------------------------------------------------

--
-- Table structure for table `games`
--

CREATE TABLE `games` (
                         `id` varchar(36) NOT NULL,
                         `host_id` varchar(36) NOT NULL,
                         `invite_code` int(11) NOT NULL,
                         `type` enum('SOLO','MULTIPLAYER') NOT NULL,
                         `status` enum('PENDING','IN_PROGRESS','FINISHED') NOT NULL,
                         `created_at` timestamp NULL DEFAULT current_timestamp(),
                         `started_at` timestamp NULL DEFAULT NULL,
                         `ended_at` timestamp NULL DEFAULT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_uca1400_ai_ci;

-- --------------------------------------------------------

--
-- Table structure for table `game_players`
--

CREATE TABLE `game_players` (
                                `game_id` varchar(36) NOT NULL,
                                `user_id` varchar(36) NOT NULL,
                                `controller_id` varchar(36) DEFAULT 'Web Controller',
                                `player_order` int(11) NOT NULL,
                                `status` enum('READY','NOT_READY') DEFAULT 'NOT_READY',
                                `game_round` int(11) DEFAULT 0,
                                `total_move_time` int(11) DEFAULT 0,
                                `is_eliminated` tinyint(1) NOT NULL DEFAULT 0,
                                `joined_at` timestamp NULL DEFAULT current_timestamp()
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_uca1400_ai_ci;


-- --------------------------------------------------------

--
-- Table structure for table `game_turns`
--

CREATE TABLE `game_turns` (
                              `id` varchar(36) NOT NULL,
                              `game_id` varchar(36) NOT NULL,
                              `player_id` varchar(36) NOT NULL,
                              `turn_number` int(11) NOT NULL,
                              `generated_sequence` text NOT NULL,
                              `sequence_length` int(11) NOT NULL,
                              `played_sequence` text DEFAULT NULL,
                              `move_time` int(11) NOT NULL DEFAULT 0,
                              `created_at` timestamp NULL DEFAULT current_timestamp()
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_uca1400_ai_ci;


-- --------------------------------------------------------

--
-- Table structure for table `scores`
--

CREATE TABLE `scores` (
                          `id` varchar(36) NOT NULL,
                          `game_id` varchar(36) NOT NULL,
                          `player_id` varchar(36) NOT NULL,
                          `round` int(11) NOT NULL,
                          `total_move_time` int(11) NOT NULL DEFAULT 0,
                          `created_at` timestamp NULL DEFAULT current_timestamp()
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_uca1400_ai_ci;


-- --------------------------------------------------------

--
-- Table structure for table `users`
--

CREATE TABLE `users` (
                         `id` varchar(36) NOT NULL,
                         `username` varchar(100) NOT NULL,
                         `email` varchar(255) DEFAULT NULL,
                         `password` varchar(255) NOT NULL,
                         `created_at` timestamp NULL DEFAULT current_timestamp(),
                         `updated_at` timestamp NULL DEFAULT current_timestamp() ON UPDATE current_timestamp()
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_uca1400_ai_ci;


--
-- Indexes for dumped tables
--

--
-- Indexes for table `games`
--
ALTER TABLE `games`
    ADD PRIMARY KEY (`id`),
    ADD KEY `host_id` (`host_id`);

--
-- Indexes for table `game_players`
--
ALTER TABLE `game_players`
    ADD PRIMARY KEY (`game_id`,`user_id`),
    ADD KEY `user_id` (`user_id`);

--
-- Indexes for table `game_turns`
--
ALTER TABLE `game_turns`
    ADD PRIMARY KEY (`id`),
    ADD KEY `game_id` (`game_id`),
    ADD KEY `user_id` (`player_id`);

--
-- Indexes for table `scores`
--
ALTER TABLE `scores`
    ADD PRIMARY KEY (`id`),
    ADD KEY `game_id` (`game_id`),
    ADD KEY `user_id` (`player_id`);

--
-- Indexes for table `users`
--
ALTER TABLE `users`
    ADD PRIMARY KEY (`id`),
    ADD UNIQUE KEY `unique_username` (`username`),
    ADD UNIQUE KEY `unique_email` (`email`);

--
-- Constraints for dumped tables
--

--
-- Constraints for table `games`
--
ALTER TABLE `games`
    ADD CONSTRAINT `games_ibfk_1` FOREIGN KEY (`host_id`) REFERENCES `users` (`id`) ON DELETE CASCADE;

--
-- Constraints for table `game_players`
--
ALTER TABLE `game_players`
    ADD CONSTRAINT `game_players_ibfk_1` FOREIGN KEY (`game_id`) REFERENCES `games` (`id`) ON DELETE CASCADE,
    ADD CONSTRAINT `game_players_ibfk_2` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE;

--
-- Constraints for table `game_turns`
--
ALTER TABLE `game_turns`
    ADD CONSTRAINT `game_turns_ibfk_1` FOREIGN KEY (`game_id`) REFERENCES `games` (`id`) ON DELETE CASCADE,
    ADD CONSTRAINT `game_turns_ibfk_2` FOREIGN KEY (`player_id`) REFERENCES `users` (`id`) ON DELETE CASCADE;

--
-- Constraints for table `scores`
--
ALTER TABLE `scores`
    ADD CONSTRAINT `scores_ibfk_1` FOREIGN KEY (`game_id`) REFERENCES `games` (`id`) ON DELETE CASCADE,
    ADD CONSTRAINT `scores_ibfk_2` FOREIGN KEY (`player_id`) REFERENCES `users` (`id`) ON DELETE CASCADE;
COMMIT;

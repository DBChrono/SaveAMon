/*  Legend  
*     ? = parameter to be filled in when code is running
*
*/

/* ---------------------------------------------------------------- Startup */

-- [center_city]
-- The city and region of the Pokemon Center the trainer is at.
SELECT city, region
FROM POKEMON_CENTER
WHERE center_id = ?;

-- [front_desk_staff]
-- The person at the front desk: the first non-doctor staff member at the center
-- (or a doctor, if the center only has doctors).
SELECT staff_id, name
FROM STAFF
WHERE center_id = ?
ORDER BY (role = 'Doctor'), staff_id
LIMIT 1;


/* ---------------------------------------------------------------- Travelling between centers */

-- [all_centers]
-- Every Pokemon Center, with how many staff and doctors it has, how many doctors
-- are free right now, and how many emergencies are waiting for a doctor.
SELECT pc.center_id, pc.city, pc.region,
       (SELECT COUNT(*) FROM STAFF s WHERE s.center_id = pc.center_id) AS staff,
       (SELECT COUNT(*) FROM STAFF s WHERE s.center_id = pc.center_id AND s.role = 'Doctor') AS doctors,
       (SELECT COUNT(*) FROM STAFF s
        WHERE s.center_id = pc.center_id AND s.role = 'Doctor'
          AND NOT EXISTS (SELECT 1 FROM EMERGENCY_OPERATION eo
                          WHERE eo.performed_by = s.staff_id AND eo.end_time IS NULL)) AS free_doctors,
       (SELECT COUNT(*) FROM VISIT v
        WHERE v.center_id = pc.center_id AND v.check_out IS NULL AND v.is_emergency
          AND NOT EXISTS (SELECT 1 FROM EMERGENCY_OPERATION eo WHERE eo.visit_id = v.visit_id)) AS waiting
FROM POKEMON_CENTER pc
ORDER BY pc.region, pc.city;

-- [transfer_visit]
-- Moves a waiting Pokemon's visit to another center.
-- Values: new center_id, visit_id
UPDATE VISIT
SET center_id = ?
WHERE visit_id = ?;


/* ---------------------------------------------------------------- Trainer and Pokemon records */

-- [insert_trainer]
INSERT INTO TRAINER(name, phone, hometown, region)
VALUES (?, ?, ?, ?);

-- [last_trainer_id]
-- The trainer_id this connection just created.
SELECT currval(pg_get_serial_sequence('trainer', 'trainer_id'));

-- [find_species_by_name]
SELECT dex_num, species_name, base_hp
FROM SPECIES
WHERE LOWER(species_name) = LOWER(?);

-- [find_species_by_number]
SELECT dex_num, species_name, base_hp
FROM SPECIES
WHERE dex_num = ?;

-- [insert_pokemon]
INSERT INTO POKEMON(trainer_id, dex_num, nickname, level, gender, max_hp)
VALUES (?, ?, ?, ?, ?, ?);

-- [last_pokemon_id]
SELECT currval(pg_get_serial_sequence('pokemon', 'pokemon_id'));

-- [trainer_team]
-- Every Pokemon a trainer has registered, with its most recent visit (if any)
-- and the doctor operating on it right now (if any).
SELECT COALESCE(p.nickname, s.species_name), s.species_name, p.level, p.gender, p.max_hp,
       v.visit_id, v.status_condition, v.check_out, v.is_emergency, st.name
FROM POKEMON p
JOIN SPECIES s ON s.dex_num = p.dex_num
LEFT JOIN VISIT v ON v.pokemon_id = p.pokemon_id
     AND v.visit_id = (SELECT MAX(v2.visit_id) FROM VISIT v2 WHERE v2.pokemon_id = p.pokemon_id)
LEFT JOIN EMERGENCY_OPERATION eo ON eo.visit_id = v.visit_id AND eo.end_time IS NULL
LEFT JOIN STAFF st ON st.staff_id = eo.performed_by
WHERE p.trainer_id = ?
ORDER BY p.pokemon_id;


/* ---------------------------------------------------------------- Visits */

-- [insert_visit]
-- Values: pokemon_id, center_id, registered_by, status_condition, hp_on_arrival, is_emergency
INSERT INTO VISIT(pokemon_id, center_id, registered_by, check_in, status_condition, hp_on_arrival, is_emergency)
VALUES (?, ?, ?, CURRENT_TIMESTAMP, ?, ?, ?);

-- [last_visit_id]
SELECT currval(pg_get_serial_sequence('visit', 'visit_id'));

-- [check_out_visit]
UPDATE VISIT
SET check_out = CURRENT_TIMESTAMP
WHERE visit_id = ?;

-- [waiting_queue]
-- Every Pokemon still checked in at the center, in the order they arrived,
-- with the doctor treating it (if any).
SELECT v.visit_id, COALESCE(p.nickname, s.species_name), s.species_name, t.name, v.status_condition,
       v.hp_on_arrival, p.max_hp, v.check_in, v.is_emergency, st.name
FROM VISIT v
JOIN POKEMON p ON p.pokemon_id = v.pokemon_id
JOIN SPECIES s ON s.dex_num = p.dex_num
JOIN TRAINER t ON t.trainer_id = p.trainer_id
LEFT JOIN EMERGENCY_OPERATION eo ON eo.visit_id = v.visit_id
LEFT JOIN STAFF st ON st.staff_id = eo.performed_by
WHERE v.center_id = ? AND v.check_out IS NULL
ORDER BY v.check_in;

-- [count_waiting_emergencies]
-- How many emergencies are checked in but don't have a doctor yet.
SELECT COUNT(*)
FROM VISIT v
WHERE v.center_id = ? AND v.check_out IS NULL AND v.is_emergency
  AND NOT EXISTS (SELECT 1 FROM EMERGENCY_OPERATION eo WHERE eo.visit_id = v.visit_id);

-- [next_waiting_emergency]
-- The emergency that has waited longest for a doctor.
SELECT v.visit_id, v.status_condition, COALESCE(p.nickname, s.species_name)
FROM VISIT v
JOIN POKEMON p ON p.pokemon_id = v.pokemon_id
JOIN SPECIES s ON s.dex_num = p.dex_num
WHERE v.center_id = ? AND v.check_out IS NULL AND v.is_emergency
  AND NOT EXISTS (SELECT 1 FROM EMERGENCY_OPERATION eo WHERE eo.visit_id = v.visit_id)
ORDER BY v.check_in
LIMIT 1;


/* ---------------------------------------------------------------- Doctors and operations */

-- [find_free_doctor]
-- A doctor is busy while they have an operation with no end_time.
SELECT s.staff_id, s.name
FROM STAFF s
WHERE s.center_id = ? AND s.role = 'Doctor'
  AND NOT EXISTS (SELECT 1 FROM EMERGENCY_OPERATION eo
                  WHERE eo.performed_by = s.staff_id AND eo.end_time IS NULL)
ORDER BY s.staff_id
LIMIT 1;

-- [start_operation]
-- Values: visit_id, performed_by, procedure_type
INSERT INTO EMERGENCY_OPERATION(visit_id, performed_by, procedure_type, start_time)
VALUES (?, ?, ?, CURRENT_TIMESTAMP);

-- [visit_doctor]
-- The doctor treating a visit, if one has been assigned.
SELECT s.name
FROM EMERGENCY_OPERATION eo
JOIN STAFF s ON s.staff_id = eo.performed_by
WHERE eo.visit_id = ?;

-- [doctors_board]
-- Every doctor at the center and the operation they're doing right now (if any).
SELECT s.name, COALESCE(p.nickname, sp.species_name), eo.procedure_type, eo.start_time, eo.visit_id
FROM STAFF s
LEFT JOIN EMERGENCY_OPERATION eo ON eo.performed_by = s.staff_id AND eo.end_time IS NULL
LEFT JOIN VISIT v ON v.visit_id = eo.visit_id
LEFT JOIN POKEMON p ON p.pokemon_id = v.pokemon_id
LEFT JOIN SPECIES sp ON sp.dex_num = p.dex_num
WHERE s.center_id = ? AND s.role = 'Doctor'
ORDER BY s.name;

-- [operations_in_progress]
SELECT s.name, COALESCE(p.nickname, sp.species_name), eo.procedure_type, eo.visit_id
FROM EMERGENCY_OPERATION eo
JOIN STAFF s ON s.staff_id = eo.performed_by
JOIN VISIT v ON v.visit_id = eo.visit_id
JOIN POKEMON p ON p.pokemon_id = v.pokemon_id
JOIN SPECIES sp ON sp.dex_num = p.dex_num
WHERE v.center_id = ? AND eo.end_time IS NULL
ORDER BY eo.start_time;

-- [finish_operation]
-- Values: outcome, visit_id
UPDATE EMERGENCY_OPERATION
SET end_time = CURRENT_TIMESTAMP, outcome = ?
WHERE visit_id = ?;


/* ---------------------------------------------------------------- Items */

-- [find_item_by_name]
SELECT item_id, item_name, effect
FROM ITEM
WHERE LOWER(item_name) = LOWER(?);

-- [random_items]
-- The items a doctor calls for in the operation minigame.
SELECT item_id, item_name
FROM ITEM
ORDER BY random()
LIMIT 3;

-- [record_item_used]
-- Values: visit_id, item_id
INSERT INTO ITEM_USED(visit_id, item_id, quantity)
VALUES (?, ?, 1);

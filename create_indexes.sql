DROP INDEX IF EXISTS trainer_name_index;
DROP INDEX IF EXISTS pokemon_trainer_index;
DROP INDEX IF EXISTS visit_pokemon_index;
DROP INDEX IF EXISTS visit_center_open_index;
DROP INDEX IF EXISTS operation_doctor_index;
DROP INDEX IF EXISTS staff_center_index;

/* Find a trainer by name */
CREATE INDEX trainer_name_index
ON TRAINER
USING BTREE (name);

/* Find all Pokemon owned by a trainer */
CREATE INDEX pokemon_trainer_index
ON POKEMON
USING BTREE (trainer_id);

/* Find all visits for a Pokemon */
CREATE INDEX visit_pokemon_index
ON VISIT
USING BTREE (pokemon_id, visit_id);

/* Find all visits for a center that are still open, in order of arrival. */
CREATE INDEX visit_center_open_index
ON VISIT
USING BTREE (center_id, check_out, check_in);

/* Find all operations for a doctor that are still open. */
CREATE INDEX operation_doctor_index
ON EMERGENCY_OPERATION
USING BTREE (performed_by, end_time);

/* Find all staff at a center, by role. */
CREATE INDEX staff_center_index
ON STAFF
USING BTREE (center_id, role);
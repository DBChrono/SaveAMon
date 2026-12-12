DROP TABLE IF EXISTS SPECIES, ITEM, POKEMON_CENTER, STAFF, TRAINER, POKEMON, VISIT, EMERGENCY_OPERATION, ITEM_USED;

CREATE TABLE SPECIES(dex_num int, species_name varchar(40) not null, primary_type varchar(12) not null,
                    secondary_type varchar(12), base_hp int, is_legendary boolean,
                    PRIMARY KEY (dex_num));
\copy SPECIES FROM 'data/species.csv' WITH DELIMITER ',' CSV HEADER;

CREATE TABLE ITEM(item_id int, item_name varchar(40) not null, category varchar(20), effect text,
                    PRIMARY KEY (item_id));
\copy ITEM FROM 'data/items.csv' WITH DELIMITER ',' CSV HEADER;

CREATE TABLE POKEMON_CENTER(center_id serial, city varchar(40) not null, region varchar(20) not null, phone varchar(20),
                    PRIMARY KEY (center_id));

CREATE TABLE STAFF(staff_id serial, center_id int not null, name varchar(30) not null, role varchar(20) not null, hire_date date,
                    PRIMARY KEY (staff_id),
                    FOREIGN KEY (center_id) REFERENCES POKEMON_CENTER(center_id));

CREATE TABLE TRAINER(trainer_id serial, name varchar(30) not null, phone varchar(20), hometown varchar(40), region varchar(20),
                    PRIMARY KEY (trainer_id));

CREATE TABLE POKEMON(pokemon_id serial, trainer_id int not null, dex_num int not null, nickname varchar(30), level int not null, 
                    gender char(1), max_hp int not null,
                    PRIMARY KEY (pokemon_id),
                    FOREIGN KEY (trainer_id) REFERENCES TRAINER(trainer_id),
                    FOREIGN KEY (dex_num) REFERENCES SPECIES(dex_num));

CREATE TABLE VISIT(visit_id serial, pokemon_id int not null, center_id int not null,
                    registered_by int not null, check_in timestamp not null, check_out timestamp,
                    status_condition varchar(15), hp_on_arrival int, is_emergency boolean not null,
                    PRIMARY KEY (visit_id),
                    FOREIGN KEY (pokemon_id) REFERENCES POKEMON(pokemon_id),
                    FOREIGN KEY (center_id) REFERENCES POKEMON_CENTER(center_id),
                    FOREIGN KEY (registered_by) REFERENCES STAFF(staff_id));

CREATE TABLE EMERGENCY_OPERATION(visit_id int, performed_by int not null, procedure_type varchar(40) not null, start_time timestamp not null,
                    end_time timestamp, outcome varchar(20),
                    PRIMARY KEY (visit_id),
                    FOREIGN KEY (visit_id) REFERENCES VISIT(visit_id),
                    FOREIGN KEY (performed_by) REFERENCES STAFF(staff_id));

CREATE TABLE ITEM_USED(visit_id int, item_id int, quantity int not null,
                    PRIMARY KEY (visit_id, item_id),
                    FOREIGN KEY (visit_id) REFERENCES VISIT(visit_id),
                    FOREIGN KEY (item_id) REFERENCES ITEM(item_id));
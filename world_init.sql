/* (center_id, city, region, phone) */
insert into pokemon_center values (default, 'Pewter City',    'Kanto', '555-0101');
insert into pokemon_center values (default, 'Cerulean City',  'Kanto', '555-0102');
insert into pokemon_center values (default, 'Goldenrod City', 'Johto', '555-0201');

/* (staff_id, center_id, name, role, hire_date) */
insert into staff values (default, 1, 'Maple Reyes',    'Nurse',        '2021-03-15');
insert into staff values (default, 1, 'Oren Whitley',  'Doctor',       '2018-07-01');
insert into staff values (default, 1, 'Sana Kim',      'Receptionist', '2023-01-09');
insert into staff values (default, 2, 'Lena Fairhart', 'Nurse',        '2020-05-20');
insert into staff values (default, 2, 'Marcus Dale',     'Doctor',       '2016-11-11');
insert into staff values (default, 3, 'Ivy Tanaka',   'Nurse',        '2022-08-30');
insert into staff values (default, 3, 'Rhett Osei',     'Doctor',       '2019-02-14');

/* (trainer_id, name, phone, hometown, region) */
insert into trainer values (default, 'Kai Mendoza',   '555-1001', 'Pallet Town',    'Kanto');
insert into trainer values (default, 'Rosa Lindqvist', '555-1002', 'Viridian City',  'Kanto');
insert into trainer values (default, 'Theo Park',      '555-1003', 'New Bark Town',  'Johto');
insert into trainer values (default, 'Amara Okafor',    '555-1004', 'Cerulean City',  'Kanto');
insert into trainer values (default, 'Jun Sato',      '555-1005', 'Goldenrod City', 'Johto');

/*(pokemon_id, trainer_id, dex_num, name, level, gender, hp)*/
insert into pokemon values (default, 1,  25, 'Sparky', 32, 'M',  78);
insert into pokemon values (default, 1,   6, 'Blaze',  55, 'M', 175);
insert into pokemon values (default, 2, 143, null,     48, 'F', 220);
insert into pokemon values (default, 2,  39, 'Melody', 22, 'F',  95);
insert into pokemon values (default, 3, 155, 'Ember',  18, 'M',  52);
insert into pokemon values (default, 3,  94, 'Shade',  61, 'M', 160);
insert into pokemon values (default, 4, 131, 'Nessie', 44, 'F', 210);
insert into pokemon values (default, 4,   7, 'Shelly', 12, 'F',  35);
insert into pokemon values (default, 5, 133, 'Fuzz',   20, 'U',  60);
insert into pokemon values (default, 5, 448, 'Aura',   50, 'M', 150);

/* (visit_id, pokemon_id, center_id, staff_id, check_in, check_out, status_condition, bill_amount, is_emergency) */
insert into visit values (default, 1,  1, 1, '2026-10-20 09:00', '2026-10-20 11:00', 'Paralyzed', 20,  false);
insert into visit values (default, 2,  1, 3, '2026-11-07 14:30', '2026-11-09 10:00', 'Fainted',   0,   true);
insert into visit values (default, 3,  2, 4, '2026-11-11 08:15', '2026-11-11 09:45', 'Asleep',    140, false);
insert into visit values (default, 6,  3, 6, '2026-11-14 16:00', '2026-11-15 12:00', 'Poisoned',  35,  false);
insert into visit values (default, 7,  2, 4, '2026-11-17 19:20', null,               'Fainted',   0,   true);
insert into visit values (default, 8,  1, 1, '2026-11-19 13:00', null,               'Burned',    10,  false);
insert into visit values (default, 1,  1, 3, '2026-11-19 15:30', null,               'None',      40,  false);
insert into visit values (default, 10, 3, 6, '2026-10-30 10:00', '2026-10-31 10:00', 'Fainted',   0,   true);
insert into visit values (default, 9,  3, 6, '2026-11-19 10:45', null,               'Frozen',    25,  false);

/* (visit_id, performed_by, procedure_type, start_time, end_time, outcome) */
insert into emergency_operation values (2, 2, 'Wing membrane repair',   '2026-11-07 15:30', '2026-11-07 18:30', 'Successful');
insert into emergency_operation values (5, 5, 'Shell fracture surgery', '2026-11-17 19:50', null,               'Critical');
insert into emergency_operation values (8, 7, 'Revival therapy',        '2026-10-30 10:20', '2026-10-30 12:00', 'Stable');

/* (visit_id, item_id, quantity) */
insert into item_used values (1, (select item_id from item where item_name = 'Paralyze Heal'), 1);
insert into item_used values (1, (select item_id from item where item_name = 'Potion'),        2);
insert into item_used values (2, (select item_id from item where item_name = 'Max Revive'),    1);
insert into item_used values (2, (select item_id from item where item_name = 'Hyper Potion'),  3);
insert into item_used values (3, (select item_id from item where item_name = 'Awakening'),     1);
insert into item_used values (4, (select item_id from item where item_name = 'Antidote'),      1);
insert into item_used values (4, (select item_id from item where item_name = 'Super Potion'),  2);
insert into item_used values (5, (select item_id from item where item_name = 'Revive'),        1);
insert into item_used values (5, (select item_id from item where item_name = 'Full Restore'),  2);
insert into item_used values (6, (select item_id from item where item_name = 'Burn Heal'),     1);
insert into item_used values (8, (select item_id from item where item_name = 'Revive'),        1);
insert into item_used values (8, (select item_id from item where item_name = 'Max Potion'),    1);
insert into item_used values (9, (select item_id from item where item_name = 'Ice Heal'),      1);
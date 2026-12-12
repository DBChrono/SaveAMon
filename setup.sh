#!/bin/sh

cs166_psql $USER'_Pokemon_DB' < create_tables.sql
cs166_psql $USER'_Pokemon_DB' < world_init.sql
cs166_psql $USER'_Pokemon_DB' < create_indexes.sql
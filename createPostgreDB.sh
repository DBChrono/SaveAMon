#! /bin/bash
#! /bin/bash
echo "creating db named ... "$USER"_Pokemon_DB"
cs166_createdb $USER'_Pokemon_DB'
cs166_db_status

#export DB_NAME=$USER"_DB"
#echo "creating db named ... "$DB_NAME
#createdb -h localhost -p $PGPORT $DB_NAME
#pg_ctl status

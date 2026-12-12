#!/bin/bash

psql -h localhost -p $PGPORT $USER'_Pokemon_DB' < create_tables.sql > /dev/null
psql -h localhost -p $PGPORT $USER'_Pokemon_DB' < world_init.sql > /dev/null

echo "Query time without indexes"
cat <(echo '\timing') queries.sql | psql -h localhost -p $PGPORT $USER'_Pokemon_DB' | grep Time | awk -F "Time" '{print "Query" FNR $2;}'

psql -h localhost -p $PGPORT $USER'_Pokemon_DB' < create_indexes.sql > /dev/null

echo "Query time with indexes"
cat <(echo '\timing') queries.sql | psql -h localhost -p $PGPORT $USER'_Pokemon_DB' | grep Time | awk -F "Time" '{print "Query" FNR $2;}'
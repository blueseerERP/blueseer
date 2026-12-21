#!/bin/bash

###  This script essentially does three things :
###  1) creates database schema
###  2) creates user 'bs_user' with password
###  3) loads some default data from
###  comma delimited (and some semicolon delimited) files found in the data/* directory
###
###
###  The database schema can be found in data/blueseer.schema (See below 
###  where it attempts to create this
###  User is a simple 'create' statement....the bs.cfg file created below has 
###  the USER and PASS variables set with 'bs_user' and 'bsPasswd' respectively.
###  new versions of postgresql have stricter requirements for the password.   
###  You should obviously change this in a production environment anyway.  If you do,
###  make sure you change it in the bs.cfg file as well...for each client user
###  NOTE!!!  newer version of MySQL set security variables by default to
###  prevent loading data from local directories.  You will have to adjust the 
###  Global variable 'local_infile' in your MySQL instance.  Something like:
###  'show global variables like 'local_infile';
###  'set global local_infile = 'ON';

defaulthost=localhost
defaultlang=en


export LC_ALL=C.UTF-8
export LANG=C.UTF-8
unset LANGUAGE

echo ''
echo ''
echo ''
echo "NOTE: This script file loads data from files in the data dir into "
echo "your postgresql instance.  Newer versions of postgesql have a security  "
echo "feature which disables loading using 'local data infile'.  "
echo "You may need to ensure this is enabled before loading the data. "
echo "Read the comments in this script for determining this setting "
echo ""
echo ""
echo ""
echo -n "Enter the IP addr of database server: 'localhost' default=localhost: "
read IP

if [[ "$IP" == "" ]]; then
	IP=$defaulthost
fi

echo -n "Enter the administrator password for the PostgreSQL Database: "
read PASS
echo ""
echo ""
echo -n "Enter database name (Default = bsdb): "
read DB
if [[ "$DB" == "" ]]; then
	DB="bsdb"
fi
echo ""
echo ""
echo "choose your two character language code from the options below..."
echo "en=english"
echo "fr=french"
echo "es=spanish"
echo "tr=turkish"
echo "de=german"
echo -n "Enter the two character language code (en, es, fr, etc) default=en: "
read LANG

if [ ${#LANG} -ge 3 ]; then echo "you entered more than two characters...try again"; exit
else
	echo "you enter $LANG ...proceeding"
fi


if [[ "$LANG" == "" ]]; then
	LANG=$defaultlang
fi

LANG=$(echo $LANG | tr '[:upper:]' '[:lower:]')

COUNTRY="US"
if [[ "$LANG" == "es" ]]; then
	COUNTRY="ES"
fi
if [[ "$LANG" == "fr" ]]; then
	COUNTRY="FR"
fi
if [[ "$LANG" == "tr" ]]; then
	COUNTRY="TR"
fi
if [[ "$LANG" == "de" ]]; then
	COUNTRY="DE"
fi


ROOT=postgres
DBUSER=bs_user

PGPASSWORD=$PASS
export PGPASSWORD

echo ""
echo ""
echo "creating blueseer config file...."
echo "DBTYPE=postgresql" >bs.cfg
echo "DB=$DB" >>bs.cfg
echo "USER=bs_user" >>bs.cfg
echo "PASS=bsPasswd" >>bs.cfg
echo "IP=$IP" >>bs.cfg
echo "PORT=5432" >>bs.cfg
echo "DRIVER=org.postgresql.Driver" >>bs.cfg
echo "LANGUAGE=$LANG" >>bs.cfg
echo "COUNTRY=$COUNTRY" >>bs.cfg

cd data

echo "creating database schema for database $DB...."

# 1. Connect to the 'postgres' maintenance DB to drop and recreate the target DB
psql -X -v ON_ERROR_STOP=1 -h "$IP" -p "$PORT" -U "$ROOT" -d postgres <<EOF
DROP DATABASE IF EXISTS "$DB" WITH (FORCE);
CREATE DATABASE "$DB";
EOF

DB_EXISTS=$(psql -h "$IP" -p "$PORT" -U "$ROOT" -d postgres -tAc "SELECT 1 FROM pg_database WHERE datname = '$DB'")

if [ "$DB_EXISTS" != "1" ]; then
    echo "Database '$DB' does not exist. Creating it..."
    psql -h "$IP" -p "$PORT" -U "$ROOT" -d postgres -v ON_ERROR_STOP=1 \
      -c "CREATE DATABASE $DB;"
else
    echo "Database '$DB' already exists."
fi

#  The next line loads the database and table definitions
echo "Creating Database schema..."
psql -X -q -h "$IP" -p "$PORT" -U "$ROOT" -d "$DB" -f blueseer.psql



echo "Deleting user $DBUSER if exists"
psql -X -q -h "$IP" -p "$PORT" -U "$ROOT" -d postgres -v ON_ERROR_STOP=1 -c "DROP USER IF EXISTS $DBUSER"

echo "Creating user '$DBUSER' and granting permissions on '$DB'..."
psql -X -q -h "$IP" -p "$PORT" -U "$ROOT" -d postgres -v ON_ERROR_STOP=1 -c "CREATE USER $DBUSER WITH ENCRYPTED PASSWORD 'bsPasswd'";

psql -X -h "$IP" -p "$PORT" -U "$ROOT" -d $DB -v ON_ERROR_STOP=1 <<EOF
-- Grant database connection
GRANT CONNECT ON DATABASE $DB TO $DBUSER;

-- Grant schema privileges (required for PostgreSQL 15+)
GRANT USAGE, CREATE ON SCHEMA public TO $DBUSER;

-- Grant privileges on existing tables and sequences
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO $DBUSER;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO $DBUSER;

-- Grant privileges on future tables and sequences
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO $DBUSER;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT USAGE, SELECT ON SEQUENCES TO $DBUSER;
EOF


echo "Loading some data....."
cd $LANG
echo "language directory: $LANG"
psql -X -q -h "$IP" -p "$PORT" -U "$ROOT" -d "$DB" -f sq_postgresql.txt
cd ..



echo 'Finished install!   '
echo ''
echo ''
echo ''
echo ''
echo ''
echo 'you can launch by running ./login.sh in the parent directory'
echo 'you may have to set perms to 755 on login.sh'
echo ''
echo ''
echo 'Optionally...you can launch by typing the following at the command line: '
echo 'NOTE:  make sure you are in the parent blueseer directory!! '
echo ''
echo ''
echo 'jre26/bin/java -cp ".:dist/*" bsmf.MainFrame'
echo ''
echo ''
echo 'NOTE:'
echo 'login and password are admin and admin respectively'
echo ''
echo ''

unset PGPASSWORD

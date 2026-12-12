#!/bin/sh

rm -f *.class

export CLASSPATH=$CLASSPATH:$PWD/pg73jdbc3.jar
javac PokemonCenter.java

java PokemonCenter $USER"_Pokemon_DB" $PGPORT $USER
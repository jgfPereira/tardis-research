#!/bin/bash

JAR=satcomms.jar
BASE_PORT=12345
CONTACT_ADDR=moltres-01
CONTACT_PORT=12345
DIR=$(pwd)

# === Launch all nodes in parallel ===
ssh moltres-01 "cd $DIR && ./launch.sh 0 16 moltres-01 $BASE_PORT $CONTACT_ADDR $CONTACT_PORT $JAR" &
ssh moltres-02 "cd $DIR && ./launch.sh 17 33 moltres-02 $BASE_PORT $CONTACT_ADDR $CONTACT_PORT $JAR" &
ssh moltres-03 "cd $DIR && ./launch.sh 34 49 moltres-03 $BASE_PORT $CONTACT_ADDR $CONTACT_PORT $JAR" &

# === Wait for all background jobs to finish ===
wait

echo "All cluster node launch scripts completed."

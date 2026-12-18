#!/bin/bash

# === Parameters ===
START_IDX=$1         # e.g., 0
END_IDX=$2           # e.g., 16
HOST_ADDR=$3         # e.g., moltres-01
BASE_PORT=$4         # e.g., 12345
CONTACT_ADDR=$5      # e.g., moltres-01
CONTACT_PORT=$6      # e.g., 12345
JAR_PATH=$7          # e.g., /home/user/satcomms/satcomms.jar

# === Check input ===
if [[ -z "$START_IDX" || -z "$END_IDX" || -z "$HOST_ADDR" || -z "$BASE_PORT" || -z "$CONTACT_ADDR" || -z "$CONTACT_PORT" || -z "$JAR_PATH" ]]; then
  echo "Usage: $0 <start_idx> <end_idx> <host_addr> <base_port> <contact_addr> <contact_port> <jar_path>"
  exit 1
fi

# === Launch Loop ===
for ((i=START_IDX; i<=END_IDX; i++)); do
  PORT=$((BASE_PORT + i))

  echo "Launching node $i on port $PORT..."

  if [[ $PORT -eq $BASE_PORT ]]; then
    java -DlogFilename=node$i.log -jar "$JAR_PATH" address=$HOST_ADDR port=$PORT &
  else
    java -DlogFilename=node$i.log -jar "$JAR_PATH" contact=$CONTACT_ADDR:$CONTACT_PORT address=$HOST_ADDR port=$PORT &
  fi
done

wait

echo "All nodes in range [$START_IDX-$END_IDX] terminated."

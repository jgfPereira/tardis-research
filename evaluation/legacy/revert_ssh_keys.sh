#!/bin/bash

# === Parameters ===
REMOTE_NODES=("$@")  # List of hostnames passed as arguments

KEY_PATH="$HOME/.ssh/id_rsa.pub"

# === Check if public key exists ===
if [[ ! -f "$KEY_PATH" ]]; then
  echo "Public key not found at $KEY_PATH"
  exit 1
fi

# === Read the public key ===
PUB_KEY=$(cat "$KEY_PATH")

# === Remove the key from each node ===
for NODE in "${REMOTE_NODES[@]}"; do
  echo "🔧 Reverting SSH key access on $NODE..."
  ssh "$NODE" "sed -i '/$PUB_KEY/d' ~/.ssh/authorized_keys"
done

echo "SSH key access reverted from specified nodes."

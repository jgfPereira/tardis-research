#!/bin/bash

# === Parameters ===
REMOTE_NODES=("$@")  # List of hostnames passed as arguments

# === Check if ssh key exists, if not generate it ===
KEY_PATH="$HOME/.ssh/id_rsa"
if [[ ! -f "$KEY_PATH" ]]; then
  echo "No SSH key found. Generating one..."
  ssh-keygen -t rsa -b 4096 -f "$KEY_PATH" -N ""
else
  echo "SSH key already exists at $KEY_PATH"
fi

# === Copy SSH key to each remote node ===
for NODE in "${REMOTE_NODES[@]}"; do
  echo "Setting up SSH access for $NODE..."
  ssh-copy-id "$NODE"
done

echo "Passwordless SSH setup complete."

#!/bin/bash

METRICS_DIR=$1
MODE=$2

echo "Running Message Metrics Analysis..."
python3 analyze_message_metrics.py -d "$METRICS_DIR" -m "$MODE"

echo
echo "Running State Metrics Analysis..."
python3 analyze_state_metrics.py -d "$METRICS_DIR" -m "$MODE"

echo
echo "Running Error Metrics Analysis..."
python3 analyze_error_metrics.py -d "$METRICS_DIR" -m "$MODE"

echo
echo "All analyses completed."

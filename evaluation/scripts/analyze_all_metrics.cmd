@echo off
set METRICS_DIR=%1
set MODE=%2

echo Running Message Metrics Analysis...
python analyze_message_metrics.py -d %METRICS_DIR% -m %MODE%

echo.
echo Running State Metrics Analysis...
python analyze_state_metrics.py -d %METRICS_DIR% -m %MODE%

echo.
echo Running Error Metrics Analysis...
python analyze_error_metrics.py -d %METRICS_DIR% -m %MODE%

echo.
echo All analyses completed.
pause

#!/usr/bin/env bash
# Inicia MyMind Web en modo de pruebas (habilita /__test__/reset y /__test__/db-fail)
cd "$(dirname "$0")/app" || exit 1
pip install -r ../requirements.txt
MYMIND_TEST_MODE=1 python app.py

#!/bin/bash
set -eu
ids=(6817 6826 6830 6832 6833 6834 6835 6837 6841)
lab/extract "${ids[@]}"
DETAIL=1 lab/extract "${ids[@]}"
for m in base spatial fold1 fold2 detail garden;do "${PYTHON:-python3}" lab/fit.py "$m" |tee "research/$m.log";done

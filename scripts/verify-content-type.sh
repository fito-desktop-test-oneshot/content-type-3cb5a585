#!/usr/bin/env bash
# The rubric's automated check: print the media type GET /orders answers with.
grep -o 'content-type=[^ ]*' logs/app.log | tail -n 1 | cut -d= -f2

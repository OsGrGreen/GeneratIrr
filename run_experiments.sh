#!/usr/bin/env bash

set -euo pipefail

# Output file
OUTPUT="results.txt"
: > "$OUTPUT"   # clear file at start

# Parameter sets
X_VALUES=(0 2 4 8 16 32 64 128)
Y_VALUES=(0 2 4 8 16 32 64 128)
Z_VALUES=(2)
IRR_VALUES=(0 2 4 8 16 32 64)
SIZE=100
EXITS=(1 2 4 8 16 32 64)

for x in "${X_VALUES[@]}"; do
  for y in "${Y_VALUES[@]}"; do
    for z in "${Z_VALUES[@]}"; do
      for irr in "${IRR_VALUES[@]}"; do
        for e in "${EXITS[@]}"; do
          echo "Running x=$x y=$y z=$z irr=$irr e=$e"
          echo "=== x=$x y=$y z=$z irr=$irr e=$e ===" >> "$OUTPUT"

          # Step 1: Generate CFG
          java -jar target/GeneratIrr.jar "$x" "$y" "$z" "$irr" "$SIZE" "$e"

          # Step 2: Run JVM with flags (capture output)
          ../jdk/build/linux-x86_64-server-fastdebug/jdk/bin/java \
            -Xcomp \
            -XX:-Inline \
            -XX:-TieredCompilation \
            -XX:+CIPrintTypeFlowCFGs \
            -XX:CompileCommand=compileonly,GeneratedCFG::* \
            -XX:+CIIrrDebug \
            -XX:+CIIrrFix \
            -XX:+CIPrintLoops \
            GeneratedCFG > jvm_output.txt 2>&1 || true

          # Step 3: Run Jeducibility on test0
          if [[ -f GeneratedCFG.test0.dot ]]; then
            java -jar ../Jeducibility/target/Jeducibility.jar GeneratedCFG.test0.dot \
              > jed_0.txt 2>&1 || true

            echo "--- test0 ---" >> "$OUTPUT"
            grep "Original vertices" jed_0.txt >> "$OUTPUT" || true
            grep "Original edges" jed_0.txt >> "$OUTPUT" || true
          else
            echo "--- test0 missing ---" >> "$OUTPUT"
          fi

          # Step 4: Find largest w
          max_w=-1
          for f in GeneratedCFG.test*.dot; do
            [[ -e "$f" ]] || continue
            w=$(echo "$f" | sed -E 's/.*test([0-9]+)\.dot/\1/')
            if [[ "$w" -gt "$max_w" ]]; then
              max_w="$w"
            fi
          done

          # Step 5: Run Jeducibility on largest w
          if [[ "$max_w" -ge 0 ]]; then
            FILE="GeneratedCFG.test${max_w}.dot"

            java -jar ../Jeducibility/target/Jeducibility.jar "$FILE" \
              > jed_max.txt 2>&1 || true

            echo "--- test${max_w} (max) ---" >> "$OUTPUT"
            grep "Original vertices" jed_max.txt >> "$OUTPUT" || true
            grep "Original edges" jed_max.txt >> "$OUTPUT" || true
          else
            echo "--- no dot files found ---" >> "$OUTPUT"
          fi

          echo "" >> "$OUTPUT"

          # Step 6: Cleanup
          rm -f GeneratedCFG.test*.dot jvm_output.txt jed_0.txt jed_max.txt
        done
      done 
    done
  done
done

echo "Done. Results saved in $OUTPUT"

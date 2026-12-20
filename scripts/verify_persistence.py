"""Verify a new-world, two-process seasonal canopy proof."""
import json
import sys
from pathlib import Path

attempt = Path(sys.argv[1]).resolve()
expected_parent = Path(__file__).resolve().parents[1] / 'evidence' / 'persistence'
assert attempt.parent == expected_parent, 'Not an isolated persistence attempt'
assert not list(attempt.glob('failure-*.json')), 'Native persistence failure receipt exists'
baseline = json.loads((attempt / 'baseline.json').read_text())
write = json.loads((attempt / 'success-write.json').read_text())
read = json.loads((attempt / 'success-read.json').read_text())
assert baseline['schema'] == 'bst.persistence.v2'
mode = baseline['mode']
assert mode in ('winter', 'partialAutumn', 'earlyBranchDamage')
assert len(baseline['leaves']) >= 20 and len(baseline['branches']) >= 5
assert write['leaves'] == len(baseline['savedLeaves'])
if mode == 'partialAutumn':
    assert 0 < write['leaves'] < len(baseline['leaves'])
else:
    assert write['leaves'] == 0
for stage, receipt in [('write', write), ('read', read)]:
    assert receipt['schema'] == 'bst.persistence.receipt.v2'
    assert receipt['status'] == 'PASS' and receipt['stage'] == stage
    assert receipt['attempt'] == attempt.name == baseline['attempt']
    assert receipt['worldMarker'] == baseline['worldMarker']
    assert receipt['rootState'] == baseline['rootState']
    assert receipt.get('mode', 'winter') == mode
assert (write['pid'], write['vmStart']) != (read['pid'], read['vmStart']), 'Same JVM is not a restart'
assert write['pid'] == baseline['writePid'] and write['vmStart'] == baseline['writeVmStart']
assert read['serverTick'] > write['serverTick'], 'Saved world time did not advance'
assert write['wood'] == baseline['branches']
expected = write['wood'].copy()
if mode == 'earlyBranchDamage':
    expected.remove({'pos': baseline['damageBranch'], 'state': baseline['damageBranchState']})
assert read['wood'] == expected and read['leaves'] * 2 >= len(baseline['leaves'])
assert (attempt / 'world' / 'level.dat').is_file()
assert not (attempt / 'world/data/better_seasonal_trees_tickets.dat').exists()
print(f"Native two-process persistence PASS: {attempt.name}, mode={mode}, {read['leaves']} leaves")

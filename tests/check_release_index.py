"""Exercise actual writer/source summary semantics + managed viewer installation against a release JAR.
Use JDK8+ (JAVA_HOME or PATH), then python tests/check_release_index.py.
"""
import json,os,subprocess,tempfile
from pathlib import Path
root=Path(__file__).resolve().parents[1]; jar=root/'dist'/'GTNH-Chronicle-2.2.0.jar'
home=os.environ.get('JAVA_HOME')
def java(name):return str(Path(home)/'bin'/name) if home else name
with tempfile.TemporaryDirectory() as d:
    subprocess.run([java('javac'),'-encoding','UTF-8','-cp',str(jar),'-d',d,str(root/'tests/SessionSummaryCheck.java'),str(root/'tests/ViewerFilesCheck.java')],check=True)
    cp=os.pathsep.join([str(jar),d])
    lines=subprocess.check_output([java('java'),'-cp',cp,'dev.chronicle.SessionSummaryCheck',d],text=True).strip().splitlines()
    s,b=map(Path,lines[-2:])
    summary=json.loads((s/'summary.json').read_text(encoding='utf-8'))
    assert summary['v']==2 and summary['written_events']==31 and summary['quantity_caveat']
    machine,storage=summary['device_observations'];assert machine['kind']=='machine' and machine['gui_open_observations']==2 and machine['visual_state_changes']==4
    assert storage['kind']=='storage' and 'block_x' not in storage and storage['association']=='unbound_or_unverified_window'
    assert len(summary['highlights'])>0 and summary['repeated_highlights_suppressed']>0
    input,output,fluid=machine['sampled_slot_transitions']; assert input['sampled_increase']==6 and input['sampled_decrease']==6
    assert output['sampled_increase']==1 and output['sampled_decrease']==2 # baseline is not a production transaction
    assert output['initial_slot_samples']==1 and output['max_initial_single_slot_count']==1
    assert machine['slot_delta_records_with_unstable_topology']==1
    assert fluid['unit']=='mB' and fluid['sampled_increase']==4000
    net={x['item']:x['sampled_net'] for x in summary['personal_inventory_samples']}; assert net=={'fixture:iron':-6,'fixture:plate':4}
    brick=summary['block_observations'][0]
    assert brick['direct_target_removal_observations']==1 and brick['range_neighbor_only_observations']==2
    assert summary['range_neighbor_only_observations']==2
    assert summary['crafting_operation_groups_observed']==1 and summary['crafting_callback_records_observed']==4 and summary['reward_claim_state_event_records']==1
    manifest=json.loads((b/'manifest.json').read_text(encoding='utf-8'))
    assert manifest['written_events']==1 and manifest['dropped_queue_full']==1 and manifest['dropped_queue_memory_budget']==1
    print('PASS streaming sampled slot vs personal net, meaningful highlights, unverified storage binding and separate queue-memory drop accounting.')
    subprocess.run([java('java'),'-cp',cp,'dev.chronicle.ViewerFilesCheck',d],check=True)

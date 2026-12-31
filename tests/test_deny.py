s=open('tests/test_rpc.py').read().replace("confirmed=True","confirmed=False").replace("tool=b'ARM_TEST_OK' in body and b'\"tool_call_id\"' in body","tool=b'\"tool_call_id\"' in body").replace("  if e['type']=='message_end'", """  if e['type']=='tool_execution_end':assert e['isError'] and 'ARM_TEST_OK' not in str(e['result'])
  if e['type']=='message_end'""")
exec(s)

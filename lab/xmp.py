import glob, re, json,sys,os
rows={}
for file in sorted(glob.glob(sys.argv[1]+'/IMG_*.jpg')):
 data=open(file,'rb').read(120000)
 rows[os.path.basename(file)[4:8]]={k.decode():v.decode() for k,v in re.findall(rb'crs:(\w+)="([-+.\d]+)"',data) if k not in [b'GrainSeed']}
keys=set.intersection(*(set(r) for r in rows.values()))
common={k:next(iter(rows.values()))[k] for k in keys if len({r[k] for r in rows.values()})==1}
print(json.dumps(dict(common=common,variation={i:{k:v for k,v in r.items() if k not in common} for i,r in rows.items()}),sort_keys=True,indent=2))

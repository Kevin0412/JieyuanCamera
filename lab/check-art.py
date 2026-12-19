"""Check provenance coverage and detect unreviewed PNG replacements, offline."""
import argparse, hashlib, pathlib
P=pathlib.Path
parser=argparse.ArgumentParser()
parser.add_argument('--record',action='store_true',help='Replace the local baseline after source and visual checks')
args=parser.parse_args()
art=P("app/src/main/res/drawable-nodpi")
known={}
for name in ['art-sources','effect-sources','stickers','collection']:
    for line in P('research',name+'.txt').read_text().splitlines():
        if not line or line.startswith('#'):continue
        file,*_,url=line.split()
        assert url.startswith("https://"),line
        file=P(file).stem+'.png'
        assert file not in known and (art/file).is_file(),file
        known[file]=url
files={p.name for p in art.glob('*.png')}
assert files==known.keys(),files.symmetric_difference(known)
catalogue=[row.split("\t") for row in P("shader/stickers.tsv").read_text().splitlines()]
assert len(set(row[0] for row in catalogue))==len(catalogue)
for key,title,section in catalogue:assert title and section and key+".png" in files,key
print(len(catalogue),"indexed stickers")
cash=dict(s.split('\t') for s in P('shader/cash.tsv').read_text().splitlines())
assert set(cash)=={P(f).stem for f in files if f.startswith('rogue_5_copper')},len(cash)
poems=dict(s.split("\t") for s in P("shader/poems.tsv").read_text().splitlines())
assert poems.keys()==cash.keys() and all(len(v)==16 for v in poems.values())
def digest(name):
    return hashlib.sha256(P(name).read_bytes()).hexdigest()
data=''.join(digest(art/f)+'  '+f+'\n' for f in sorted(files))
baseline=P('research/art-sha256.txt')
if args.record:baseline.write_text(data)
assert baseline.read_text()==data,'Verify changed files with their sources before --record'
print(f'{len(known)} static PNGs linked and hashed, {len(cash)} coins with names')

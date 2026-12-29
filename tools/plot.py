"""Optional plot for the recorded samples. Install matplotlib to update it."""
from pathlib import Path
import csv
from itertools import groupby
import matplotlib
matplotlib.use("Agg")
from matplotlib import pyplot as plt
from matplotlib.ticker import FuncFormatter

root = Path(__file__).resolve().parent.parent / 'docs/experiments/0.1.1-m1/client'
records = [(name,root / file) for name,file in [('A   /   Fabric + Cobblemon','A-locator.csv'),
            ('B   /   Cobbleverse without shaders','B-lite-locator.csv')] if (root/file).is_file()]
fig,axes=plt.subplots(len(records),1,figsize=(11,1.95+2.62*len(records)),squeeze=False)
fig.subplots_adjust(left=.087,right=.966,bottom=.96/(1.95+2.62*len(records)),top=1.-1.34/(1.95+2.62*len(records)),hspace=.56)
fig.patch.set_facecolor('#f6f8fa')
fig.text(.04,.944,'COMPANIONS     /     FIELD LAB                                      E2    •    TELEMETRY',color='#12646a',weight='bold',fontsize=10)
fig.text(.04,.855 if len(records)==1 else .89,'Emission anchor movement',color='#102332',weight='bold',fontsize=20)
for (label,path),axarr in zip(records,axes):
    ax=axarr[0]
    with path.open() as stream:
        rows=list(csv.DictReader(stream))
    t=[int(r['client_tick']) for r in rows]
    d=[float(r['distance_to_eye']) for r in rows]
    ax.set_title(label, loc='left', fontsize=11, color='#102332',pad=8,weight='bold')
    ax.set_facecolor('#ffffff')
    for spine in ax.spines.values():
        spine.set_visible(False)
    count=0
    for status,group in groupby(rows,key=lambda r:int(r['active_animations'])>0):
        data=list(group)
        if not status:continue
        l=int(data[0]['client_tick']);r=int(data[-1]['client_tick'])
        ax.axvspan(l-.5,r+.5,facecolor='#ffd9bc' if count==1 else '#c4eae7')
        count+=1
    ax.plot(t,d,color='#183d52',lw=1.4)
    ax.set_xlim(0,max(400,max(t)))
    ax.set_ylim(0,max(.26,min(.6,max(d)*1.1)))
    ax.set_yticks([0,.1,.2])
    ax.yaxis.set_major_formatter(FuncFormatter(lambda v,p:f'{v:.1f}'))
    ax.set_ylabel('Blocks', color='#334f5a',fontsize=9)
    ax.grid(axis='y',linewidth=.45,alpha=.45)
    ax.tick_params(labelsize=9, length=0, pad=5, colors='#465960')
    ax.set_xlabel('Client tick', color='#465960',fontsize=9)
fig.text(.04,.087 if len(records)==1 else .058,'Dark line = distance between the anchor and the eyes. Bands show an active clip. The second trial received the cut.',fontsize=9,color='#254658')
fig.text(.04,.038 if len(records)==1 else .029,'The distance follows the rig movement. Judging whether the jet leaves the mouth still needs a visual review.',fontsize=9,color='#254658')
fig.savefig(root/'locator.png',dpi=140)

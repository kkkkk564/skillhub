def lum(h):
    h=h.lstrip('#'); c=[int(h[i:i+2],16)/255 for i in (0,2,4)]
    c=[x/12.92 if x<=0.04045 else ((x+0.055)/1.055)**2.4 for x in c]
    return 0.2126*c[0]+0.7152*c[1]+0.0722*c[2]
def cr(a,b):
    la,lb=lum(a),lum(b); hi,lo=max(la,lb),min(la,lb); return (hi+0.05)/(lo+0.05)
def blend(fg,bg,a):
    f=fg.lstrip('#'); b=bg.lstrip('#')
    return '#'+''.join(f'{round(int(f[i:i+2],16)*a+int(b[i:i+2],16)*(1-a)):02X}' for i in (0,2,4))
content='#171A20'
sets={
 'current':dict(tint='#191D24',a=.66,pill='#272C50',active_icon='#655CE8',active_label='#ABA4F6',inactive='#A7AFBC'),
 'A':dict(tint='#1D2030',a=.76,pill='#5A50EA',active_icon='#FFFFFF',active_label='#FFFFFF',inactive='#A2AAB8'),
 'B':dict(tint='#20242E',a=.76,pill='#E8EBF2',active_icon='#171B23',active_label='#171B23',inactive='#A9B1BF'),
 'C':dict(tint='#1A1F29',a=1.0,pill='#2B3050',active_icon='#C6C1FF',active_label='#BDB8F8',inactive='#99A1AF'),
}
for k,v in sets.items():
    eff=blend(v['tint'],content,v['a'])
    print(f"== {k}: glass {eff}")
    print(f"   bg/glass separation vs #0F1216: {cr(eff,'#0F1216'):.2f}  vs card #191D24: {cr(eff,'#191D24'):.2f}")
    print(f"   active icon {v['active_icon']} on pill {v['pill']}: {cr(v['active_icon'],v['pill']):.2f}")
    print(f"   active label {v['active_label']} on pill {v['pill']}: {cr(v['active_label'],v['pill']):.2f}")
    print(f"   inactive {v['inactive']} on glass: {cr(v['inactive'],eff):.2f}")
print('white on #655CE8', round(cr('#FFFFFF','#655CE8'),2))
print('white on #5A50EA', round(cr('#FFFFFF','#5A50EA'),2))
print('white on #5148D9', round(cr('#FFFFFF','#5148D9'),2))

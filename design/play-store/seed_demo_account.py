"""Writes a spheres_prefs.xml holding a fictional demo account. Usage: seed.py OUT"""
import json, sys, time
from xml.sax.saxutils import escape
DAY=86400000; now=int(time.time()*1000); H=3600000
ago=lambda d: int(now-d*DAY)
def later(days):  # 9:00 local on that day
    t=time.localtime(time.time()+days*86400)
    return int(time.mktime((t.tm_year,t.tm_mon,t.tm_mday,9,0,0,0,0,-1))*1000)
def bday(in_days, year=None):
    t=time.localtime(time.time()+in_days*86400); b={"month":t.tm_mon,"day":t.tm_mday}
    if year: b["year"]=year
    return b
spheres=[dict(id="s1",name="Family",color="#eb78b0",createdAt=ago(300)),
 dict(id="s2",name="Climbing",color="#3fbf9f",createdAt=ago(301)),
 dict(id="s3",name="Uni friends",color="#5b9cf0",createdAt=ago(302)),
 dict(id="s4",name="Book club",color="#f0a83c",createdAt=ago(303))]
events=[dict(id="e1",name="Design Meetup",date=ago(1),sphereIds=[],color="#9d7ce7",createdAt=ago(1),createdBeforeLimit=True),
 dict(id="e2",name="Lena's housewarming",date=ago(24),sphereIds=["s3"],color="#e36f73",createdAt=ago(24),createdBeforeLimit=True)]
P=[];E=[];n=0
C=dict(berlin=("Berlin","Germany",52.52,13.405),hamburg=("Hamburg","Germany",53.55,9.99),munich=("Munich","Germany",48.137,11.575),
 vienna=("Vienna","Austria",48.208,16.373),lisbon=("Lisbon","Portugal",38.722,-9.139),paris=("Paris","France",48.857,2.352),
 london=("London","United Kingdom",51.507,-0.128),cph=("Copenhagen","Denmark",55.676,12.568),rome=("Rome","Italy",41.903,12.496),
 bcn=("Barcelona","Spain",41.385,2.173),ams=("Amsterdam","Netherlands",52.367,4.904),oslo=("Oslo","Norway",59.914,10.752),
 athens=("Athens","Greece",37.984,23.728),warsaw=("Warsaw","Poland",52.23,21.012),dublin=("Dublin","Ireland",53.349,-6.26))
def person(name,iv=None,last=None,q="good",city=None,sph=(),ev=(),skin=0,hair="short",hc=0,gl="none",kind="meet",**kw):
    global n; n+=1; pid=f"p{n}"
    p=dict(id=pid,name=name,intervalDays=iv,sphereIds=list(sph),eventIds=list(ev),createdAt=kw.pop("created",ago(290)),
      avatar=dict(skin=skin,hairStyle=hair,hairColor=hc,glasses=gl),**kw)
    if city: c=C[city]; p.update(city=c[0],country=c[1],lat=c[2],lng=c[3])
    P.append(p)
    if last is not None: entry(pid,kind,last,q)
    return pid
def entry(pid,kind,d,q=None,text=""):
    e=dict(id=f"x{len(E)}",personId=pid,kind=kind,text=text,at=ago(d),createdAt=ago(d))
    if q: e["quality"]=q
    E.append(e)
# weekly
person("Mum",7,2,"amazing","hamburg",["s1"],skin=0,hair="bun",hc=5,kind="call")
person("Jonas",7,8.2,"good","berlin",["s2"],skin=1,hair="curly",hc=2)
# two-weekly
person("Aylin",14,3,"amazing","berlin",["s2"],skin=2,hair="long",hc=0)
person("Karl",14,11,"good","hamburg",["s1"],skin=0,hair="short",hc=5,kind="call",birthday=bday(16,1944))
person("Felix",14,6,"good","berlin",["s2","s4"],skin=1,hair="spiky",hc=4)
# monthly
mia=person("Mia Santos",30,None,None,"lisbon",["s3","s4"],skin=2,hair="long",hc=2,birthday=bday(9,1994),
  gifts=[dict(id="g1",text="Pottery class for two"),dict(id="g2",text="That ramen cookbook"),dict(id="g3",text="Film for her camera",done=True)],
  note="Moved to Lisbon in spring. Loves ceramics, hates coriander. Ask how the studio opening went!",
  facts=[dict(id="f1",label="Partner",value="Rui"),dict(id="f2",label="Dog",value="Pixel")])
entry(mia,"call",4,"amazing","Told me about the new studio. She opens in January!")
entry(mia,"message",31,"good","Sent her the ramen place list")
entry(mia,"meet",68,"amazing","Long weekend in Lisbon")
person("Tom",30,33,"good","london",["s3"],skin=0,hair="side",hc=3)
person("Priya",30,12,"amazing","berlin",["s4"],skin=3,hair="bun",hc=6)
person("Lena",30,24,"good","berlin",["s3"],["e2"],skin=1,hair="long",hc=4)
# quarterly
person("Noah",90,20,"good","cph",["s3"],skin=0,hair="short",hc=3)
person("Zoe",90,70,"good","paris",["s3"],skin=4,hair="curly",hc=6)
person("Mateo",90,45,"amazing","bcn",["s2"],skin=2,hair="short",hc=0,gl="shades",birthday=bday(1,1993),gifts=[dict(id="g4",text="Chalk bag")])
person("Hanna",180,30,"good","vienna",["s4"],skin=0,hair="bun",hc=3)
person("Rosa",90,82,"good","rome",["s1"],skin=1,hair="curly",hc=5)
# half yearly
person("Ingrid",180,60,"good","oslo",["s3"],skin=0,hair="long",hc=3)
person("Samir",180,130,"good","ams",["s2"],skin=3,hair="spiky",hc=0)
# yearly
person("Nikos",365,120,"good","athens",[],skin=2,hair="side",hc=6)
person("Ola",365,200,"good","warsaw",[],skin=0,hair="short",hc=4,gl="glasses")
# met at the event
def met(name,note,h,fu=None,**k):
    pid=person(name,ev=["e1"],created=int(ago(1.02)+h*600000),note=note,**k)
    if fu is not None: P[-1]["followUpAt"]=later(fu)
met("Clara","builds synths in her attic",1,0,skin=0,hair="side",hc=4)
met("Dev","new in town, wants to try climbing",2,1,skin=3,hair="short",hc=6)
met("Yuna","illustrator, knows Lena",3,None,skin=1,hair="bun",hc=0)
met("Oskar","runs the ceramics co-op",4,None,skin=0,hair="curly",hc=3)
met("Ines","swap book tips",5,None,skin=2,hair="long",hc=0)
met("Ruben","hiring a motion designer",6,3,skin=4,hair="bald",hc=0)
uid="demo"; J=lambda o: json.dumps(o,ensure_ascii=False)
prefs={"auth_user":J(dict(uid=uid,name="Alex",idToken="demo")),f"cache_{uid}_spheres":J(spheres),f"cache_{uid}_events":J(events),
 f"cache_{uid}_people":J(P),f"cache_{uid}_entries":J(E),f"cache_{uid}_unlimited":"true"}
open(sys.argv[1],"w").write("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n"+"".join(f'<string name="{k}">{escape(v)}</string>\n' for k,v in prefs.items())+"</map>\n")
print(len(P),"people")

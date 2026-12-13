function rotation(raw, topics, state, now) {
  const lines = raw.split("\n"), idMap = new Map(), all = [];
  // Each row starts with its band, topic code, sense count and stable Android ID.
  for (let i = 0; i < lines.length; i++) {
    const l = lines[i], id = l.slice(3,l.indexOf("|"));
    idMap.set(id, i*3);
    for (let n = 0; n < Number(l[2]); n++) all.push(i*3+n);
  }
  const row = c => lines[Math.floor(c/3)];
  const idOf = c => { const s=row(c); return s.slice(3,s.indexOf("|")); };
  function read(c) {
    if (c == null) return null;
    const [meta,name,pos,forms,...text]=row(c).split("|");
    return {id:meta.slice(3),name,pos,forms,text,sense:c%3,topic:topics[meta.charCodeAt(1)-65]};
  }
  function token(key) {
    const [id,s]=String(key).split("/");
    const c=idMap.get(id), n=Number(s || 0);
    return c!=null && Number.isInteger(n) && n>=0 && n<Number(row(c)[2]) ? c+n : null;
  }
  const likes=new Set(state.likes), learned=new Set(state.learned);
  function eligible(c) {
    const l=row(c), id=idOf(c);
    return !learned.has(id) && state.bands.includes(l[0]) &&
      (state.topics.includes(topics[l.charCodeAt(1)-65]) || state.likedOnly && likes.has(id));
  }
  const cache=new Map();
  function order(round) {
    if(cache.has(round)) return cache.get(round);
    let x=(state.seed+Math.imul(round,0x9e3779b9))>>>0;
    const a=all.slice();
    for(let i=a.length-1;i>0;i--) {
      x=(x+0x6d2b79f5)|0;
      let z=Math.imul(x^x>>>15,1|x);
      z^=z+Math.imul(z^z>>>7,61|z);
      const j=Math.floor(((z^z>>>14)>>>0)/4294967296*(i+1));
      const tmp=a[i]; a[i]=a[j]; a[j]=tmp;
    }
    const cards=a.filter(eligible);
    if(cache.size>=3) cache.delete(cache.keys().next().value);
    cache.set(round,cards);
    return cards;
  }
  const interval=()=>state.hours*3600000;
  let cards=order(state.round), preview=null;
  function advance(t) {
    const steps=Math.max(0,Math.floor((t-state.start)/interval()));
    if(steps) {
      seek(state.index+steps);
      state.start+=steps*interval();
      preview=null;
    }
  }
  function seek(i) {
    const n=cards.length;
    if(!n){state.index=0;return}
    if(i<0 || i>=n) {
      state.round+=Math.floor(i/n);
      cards=order(state.round);
    }
    state.index=((i%n)+n)%n;
  }
  function at(delta=0) {
    if(preview!=null) {
      if(delta===0)return preview;
      if(delta>0)delta--;
    }
    const n=cards.length, i=state.index+delta;
    return n ? order(state.round+Math.floor(i/n))[((i%n)+n)%n] : null;
  }
  function move(delta) {
    seek(state.index+delta-(preview!=null && delta>0 ? 1 : 0));
    preview=null; state.start=Date.now();
  }
  function open(c,temporary=false) {
    if(c==null || c===at())return;
    const i=cards.indexOf(c);
    if(i<0 || temporary){preview=c;return}
    preview=null;state.index=i;state.start=Date.now();
  }
  function rebuild() {
    const old=cards, pos=state.index;
    cache.clear();cards=order(state.round);
    let i=pos;
    while(i<old.length && !eligible(old[i])) i++;
    if(i===old.length && old.length && cards.length)cards=order(++state.round);
    state.index=i<old.length ? cards.indexOf(old[i]) : 0;
    if(i!==pos || !old.length)state.start=Date.now();
  }
  function toggle(field,id) {
    const set=field==="likes" ? likes : learned;
    if(set.has(id))set.delete(id);else set.add(id);
    state[field]=Array.from(set);
    if(field==="learned" || state.likedOnly)rebuild();
    if(field==="learned" && preview!=null && idOf(preview)===id){
      const c=preview;preview=null;
      if(!learned.has(id) && eligible(c))open(c);
    }
  }
  function configure(settings) {
    const previous=state.hours;
    Object.assign(state,settings);preview=null;rebuild();
    if(previous!==state.hours)state.start=Date.now();
  }
  advance(now);
  return {at,token,read,open,move,toggle,configure,advance,likes,learned,
    due:()=>state.start+interval(),count:()=>cards.length};
}

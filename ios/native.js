// Variables used by Scriptable.
// icon-color: brown; icon-glyph: book-open;
// Ord 1.0.0 • Swedish words • offline, personal study. Sources in Settings.
const DATA = __DATA__;
const TOPICS = __TOPICS__;
const fm = FileManager.local();
const path = fm.joinPath(fm.libraryDirectory(),"Ord-Swedish-v1.json");
const now = Date.now();
function initial(){
  return {seed:Math.floor(Math.random()*4294967296),start:now,index:0,round:0,
    hours:24,bands:["A","B","C"],topics:TOPICS.slice(),likedOnly:false,
    font:0,size:0,likes:[],learned:[]};
}
function save(s) {
  fm.writeString(path,JSON.stringify(s));
}
let state;
if(fm.fileExists(path)) state=JSON.parse(fm.readString(path));
else {state=initial(); save(state);}
__ENGINE__
function widget() {
  const r=rotation(DATA,TOPICS,state,now);
  const card=r.read(r.at());
  const w=new ListWidget();
  w.backgroundColor=new Color("#f0ebe0");
  // Check for Reader edits between rotations. Only the shared clock changes the word.
  w.refreshAfterDate=new Date(Math.max(now+60000,Math.min(now+1800000,r.due())));
  const base=URLScheme.forRunningScript();
  w.url=base+(card ? (base.includes("?") ? "&" : "?")+"card="+encodeURIComponent(card.id+"/"+card.sense) : "");
  const family=config.widgetFamily, small=family==="small", large=family==="large" || family==="extraLarge";
  const pad=small ? 10 : 18;
  w.setPadding(9,pad,9,pad);
  const fonts=[["Georgia-Bold","Georgia","Georgia-Italic"],
    ["Palatino-Bold","Palatino-Roman","Palatino-Italic"],
    ["TimesNewRomanPS-BoldMT","TimesNewRomanPSMT","TimesNewRomanPS-ItalicMT"]][state.font];
  const sizes=(small ? [[19,13,11],[17,12,10],[17,11,9.5]] :
    large ? [[31,20,17],[27,18,15],[27,16,13]] :
    [[24,16,14],[21,14,12],[21,13,11]])[state.size];
  function line(str,i,limit){
    const t=w.addText(str);
    t.font=new Font(fonts[i],sizes[i]);
    t.textColor=new Color(i===2 ? "#695e51" : "#302b25");
    t.lineLimit=limit;t.minimumScaleFactor=small ? 0.58 : 0.68;
    t.centerAlignText();
  }
  w.addSpacer();
  if(card) {
    line(card.name,0,small ? 2 : 1);
    w.addSpacer(small ? 3 : 5);
    line("("+card.pos+") "+card.text[2*card.sense],1,2);
    w.addSpacer(small ? 3 : 5);
    line("("+card.text[2*card.sense+1]+")",2,small ? 3 : 2);
  } else line("No words remaining",2,2);
  w.addSpacer();
  return w;
}
async function reader() {
  const view=new WebView();
  const params=args.queryParameters || {};
  const html=__HTML__;
  const input=JSON.stringify([DATA,TOPICS,state,params.card || "",__ATTR__,__CREDITS__]).replace(/</g,"\\u003c");
  await view.loadHTML(html.replace("/*ORD_INPUT*/",()=>input));
  const dismissed=view.present(true).then(()=>null);
  while(true) {
    const next=view.evaluateJavaScript("window.receiveSave(completion)",true);
    const message=await Promise.race([dismissed,next]);
    if(message==null)break;
    save(JSON.parse(message));
  }
}
if(config.runsInWidget) Script.setWidget(widget());
else await reader();
Script.complete();

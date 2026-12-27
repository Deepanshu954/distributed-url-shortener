/* Study pages. The words live in lessons/*.md, map.js and data.js; this file only shows them. */
{
const $=(s,r=document)=>r.querySelector(s),$$=(s,r=document)=>[...r.querySelectorAll(s)];
const esc=s=>String(s).replace(/[&<>"']/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"})[c]);
const txt=s=>s.split(/(`[^`]+`)/).map(p=>p[0]==="`"&&p.length>1?`<code>${esc(p.slice(1,-1))}</code>`:esc(p).replace(/\*\*([^*]+)\*\*/g,"<b>$1</b>").replace(/(^|[\s(“])\*([^*\n]+)\*/g,"$1<i>$2</i>").replace(/\[([^\]]+)\]\(([^)\s]+)\)/g,'<a href="$2">$1</a>')).join("");
const dur=m=>m<60?m+" min":Math.floor(m/60)+" h"+(m%60?" "+m%60+" min":"");
const iso=d=>[d.getFullYear(),String(d.getMonth()+1).padStart(2,"0"),String(d.getDate()).padStart(2,"0")].join("-");
const slug=s=>s.toLowerCase().replace(/[^a-z0-9]+/g,"-").replace(/^-|-$/g,"");
const LESSONS=CHAPTERS.flatMap(c=>c.lessons.map(l=>({id:l[0],t:l[1],s:l[2],m:l[3],c}))),LESSON=Object.fromEntries(LESSONS.map(l=>[l.id,l]));
const today=iso(new Date());

/* ---- saved progress, only in this browser ---- */
const KEY="study-1";let st={};try{st=JSON.parse(localStorage.getItem(KEY))||{}}catch{}
const val=k=>st[k]||0;
function save(k,v){if(val(k)===v)return;st[k]=v;try{localStorage.setItem(KEY,JSON.stringify(st))}catch{}refresh()}

/* ---- exercises from data.js ---- */
const cell=v=>v==="NULL"?'<span class="nul">NULL</span>':esc(v);
const grid=(r,c="")=>`<div class="scroll"><table class="${c}"><thead><tr>${r[0].map(h=>`<th>${esc(h)}</th>`).join("")}</tr></thead><tbody>${r.slice(1).map(x=>`<tr>${x.map(v=>`<td>${cell(v)}</td>`).join("")}</tr>`).join("")||`<tr><td colspan="${r[0].length}">no rows</td></tr>`}</tbody></table></div>`;
const tables=()=>`<div><h3>emp</h3>${grid(SQLT.emp)}</div><div><h3>dept</h3>${grid(SQLT.dept)}</div>`;
const trapAns=t=>grid(t.r,"res")+`<p>${txt(t.w)}</p>`;
const writeAns=w=>`<pre>${paint(w.sql,"sql")}</pre><p style="margin-top:12px"><b>Result:</b> ${esc(w.r)}</p>`;
const progAns=p=>`<p>${txt(p.idea)}</p><pre style="margin-top:14px">${paint(p.code,"java")}</pre><p style="margin-top:14px"><b>Dry run.</b> ${txt(p.dry)}</p><p><b>Cost.</b> ${esc(p.cost)}</p>`;
const outAns=o=>`<pre>${esc(o.r)}</pre><p style="margin-top:12px">${txt(o.w)}</p>`;
const rate=id=>`<div class="row"><button class="btn" data-c="${id}" data-v="2">I can say it</button><button class="btn" data-c="${id}" data-v="1">Shaky</button></div>`;
const words=k=>k?`<div class="words">Words to say: ${k.map(w=>`<span>${esc(w)}</span>`).join("")}</div>`:"";
const trap=(id,t,code,show,ans)=>`<div class="trap" id="q-${id}"><h3><i class="dot" data-r="${id}"></i>${t}</h3><pre>${code}</pre><details><summary>${show}</summary>${ans}${rate(id)}</details></div>`;
const fold=(id,t,ans)=>`<details class="qa" id="q-${id}"><summary><i class="dot" data-r="${id}"></i><span class="q">${t}</span></summary><div class="ans">${ans}${rate(id)}</div></details>`;
function use(ids){
  const short=[],long=[];
  for(const id of ids.split(/\s+/)){
    const s=TRAPS.find(x=>x.id===id),o=OUTS.find(x=>x.id===id),w=WRITES.find(x=>x.id===id),g=PROGRAMS.find(x=>x.id===id);
    if(s)short.push(trap(id,s.t,paint(s.sql,"sql"),"Show the result",trapAns(s)));
    if(o)short.push(trap(id,"What does this print?",paint(o.code,"java"),"Show the output",outAns(o)));
    if(w)long.push(fold(id,w.t,writeAns(w)));
    if(g)long.push(fold(id,g.t,progAns(g)));
  }
  return (short.length?`<div class="traps">${short.join("")}</div>`:"")+(long.length?`<div>${long.join("")}</div>`:"");
}

/* ---- a lesson's text to HTML. The format is described in map.js ---- */
const LEX={java:"abstract|assert|boolean|break|byte|case|catch|char|class|const|continue|default|do|double|else|enum|extends|false|final|finally|float|for|if|implements|import|instanceof|int|interface|long|native|new|null|package|private|protected|public|record|return|short|static|super|switch|synchronized|this|throw|throws|transient|true|try|var|void|volatile|while",
  sql:"SELECT|FROM|WHERE|GROUP|BY|HAVING|ORDER|LIMIT|OFFSET|JOIN|LEFT|RIGHT|INNER|OUTER|FULL|CROSS|ON|AS|AND|OR|NOT|IN|IS|NULL|EXISTS|UNION|ALL|DISTINCT|CASE|WHEN|THEN|ELSE|END|INSERT|INTO|VALUES|UPDATE|SET|DELETE|TRUNCATE|DROP|CREATE|TABLE|ALTER|ADD|COLUMN|INDEX|PRIMARY|KEY|FOREIGN|REFERENCES|UNIQUE|CHECK|DEFAULT|WITH|OVER|PARTITION|ROW_NUMBER|RANK|DENSE_RANK|COUNT|SUM|AVG|MAX|MIN|COALESCE|BEGIN|COMMIT|ROLLBACK|TRANSACTION|ISOLATION|LEVEL|DESC|ASC|BETWEEN|LIKE|INT|INTEGER|VARCHAR|TEXT|EXPLAIN|GRANT|REVOKE|SAVEPOINT|VIEW"};
function paint(t,lang){
  if(!LEX[lang])return esc(t);
  const re=lang==="sql"?new RegExp("(--[^\\n]*)|('(?:''|[^'])*')|(\\u0000)|\\b("+LEX.sql+")\\b|\\b(\\d[\\d_.]*)\\b","g"):new RegExp("(\\/\\/[^\\n]*|\\/\\*[\\s\\S]*?\\*\\/)|(\"(?:\\\\.|[^\"\\\\])*\"|'(?:\\\\.|[^'\\\\])*')|(@\\w+)|\\b("+LEX.java+")\\b|\\b(\\d[\\d_.]*[LlFfDd]?)\\b","g");
  let h="",p=0,m;while(m=re.exec(t)){h+=esc(t.slice(p,m.index))+`<span class="${m[1]?"x":m[2]?"s":m[3]?"at":m[4]?"k":"n"}">${esc(m[0])}</span>`;p=re.lastIndex}
  return h+esc(t.slice(p));
}
function dia(t,a){
  const m=a.match(/^(\d+)x(\d+)\s*(.*)$/),[alt,cap]=m[3].split("|").map(s=>s.trim()),T=(x,y,s,c="")=>`<text x="${x}" y="${y}"${c?` class="${c}"`:""}>${esc(s)}</text>`;let g="",w8="";
  for(const line of t.split("\n")){if(!line.trim())continue;
    const [head,...r]=line.split("|").map(s=>s.trim()),[k,...n]=head.split(/\s+/),[x,y,w,h]=n.map(Number);
    if(k==="box"){const b=(r[0]||"").split(";").filter(Boolean),s=(r[1]||"").split(";").filter(Boolean),c=(r[2]||"").split(" ");let Y=y+h/2-(b.length*19+s.length*18)/2+14.5;
      g+=`<rect x="${x}" y="${y}" width="${w}" height="${h}" rx="8" class="${c[0]}"/>`;for(const l of b){w8+=T(x+w/2,Y,l.trim(),c[1]||"");Y+=19}for(const l of s){w8+=T(x+w/2,Y-.5,l.trim(),"m");Y+=18}}
    if(k==="group"){g+=`<rect x="${x}" y="${y}" width="${w}" height="${h}" rx="12" class="g"/>`;if(r[0])w8+=T(x+12,y+21,r[0],"m l")}
    if(k==="arrow"||k==="line"||k==="both"){g+=`<line x1="${x}" y1="${y}" x2="${w}" y2="${h}" class="${r[1]||""}"${k==="line"?"":' marker-end="url(#ah)"'}${k==="both"?' marker-start="url(#ah)"':""}/>`;if(r[0])w8+=Math.abs(w-x)>Math.abs(h-y)?T((x+w)/2,(y+h)/2-8,r[0],"m"):T((x+w)/2+9,(y+h)/2+5,r[0],"m l")}
    if(k==="text")w8+=T(x,y,r[0],r[1]||"");
    if(k==="dot")w8+=`<circle cx="${x}" cy="${y}" r="11"/>`+T(x,y+4.5,r[0],"d");
  }
  return `<figure><svg class="dia" viewBox="0 0 ${m[1]} ${m[2]}" style="max-width:${Math.round(m[1]*1.2)}px" role="img" aria-label="${esc(alt)}">${g}${w8}</svg>${cap?`<figcaption>${txt(cap)}</figcaption>`:""}</figure>`;
}
const BLOCK={dia,raw:t=>t,mine:t=>`<div class="box"><small>In my project, TinyScale</small>${md(t)}</div>`,care:(t,a)=>`<div class="box care"><small>${a?txt(a):"A common mistake"}</small>${md(t)}</div>`,try:(t,a)=>{const[q,s]=t.split("\n---\n");return `<div class="box try"><small>Try it yourself</small><p><b>${txt(a)}</b></p>${md(q)}<details><summary>Show a solution</summary><div class="sol">${md(s)}</div></details></div>`},recap:t=>`<div class="box recap"><small>Before the questions, say these without looking</small>${md(t)}</div>`};
function table(r){
  const c=r.filter(l=>!/^\|[\s|:-]+\|$/.test(l)).map(l=>l.replace(/^\||\|$/g,"").split(/(?<!\\)\|/).map(x=>x.trim().replace(/\\\|/g,"|"))),h=c[0];
  return `<div class="scroll"><table class="${h.length>2?"many":""}"><thead><tr>${h.map(x=>`<th>${txt(x)}</th>`).join("")}</tr></thead><tbody>${c.slice(1).map(l=>`<tr>${l.map((x,i)=>`<td data-l="${esc(h[i]||"")}">${txt(x)}</td>`).join("")}</tr>`).join("")}</tbody></table></div>`;
}
function md(src){
  const L=src.split("\n"),p=[];let i=0,h="",lang="";
  const until=e=>{const a=[];while(i<L.length&&L[i]!==e)a.push(L[i++]);i++;return a.join("\n")},flush=()=>{if(p.length)h+=`<p>${txt(p.join(" "))}</p>`;p.length=0};
  while(i<L.length){const s=L[i];let m;
    if(!s.trim()){flush();i++}
    else if(m=s.match(/^```(\w*)\s*(.*)/)){flush();i++;const t=until("```");h+=m[1]==="out"?`<div class="out"><small>${m[2]||(lang==="sql"?"Result":"Prints")}</small><pre>${esc(t)}</pre></div>`:`<div class="code"><pre>${paint(t,lang=m[1])}</pre></div>`}
    else if(m=s.match(/^::(\w+)\s*(.*)/)){flush();i++;h+=m[1]==="use"?use(m[2]):m[1]==="tables"?`<div class="tabs2">${tables()}</div>`:m[1]==="peek"?`<details class="peek"><summary>The two tables</summary><div class="tabs2">${tables()}</div></details>`:BLOCK[m[1]](until("::"),m[2])}
    else if(m=s.match(/^(##+) (.*)/)){flush();i++;h+=`<h${m[1].length} id="${slug(m[2])}">${txt(m[2])}</h${m[1].length}>`}
    else if(s[0]==="|"){flush();const r=[];while(i<L.length&&L[i][0]==="|")r.push(L[i++].trim());h+=table(r)}
    else if(/^(-|\d+\.) /.test(s)){flush();const o=/^\d/.test(s)?"ol":"ul",a=[],n=[];while(i<L.length&&/^(-|\d+\.) |^  +\S/.test(L[i])){/^ /.test(L[i])?a[a.length-1]+=" "+L[i].trim():(n.push(parseInt(L[i])),a.push(L[i].replace(/^(-|\d+\.) /,"")));i++}h+=`<${o}${n[0]>1?(n[1]<n[0]?" reversed":"")+` start="${n[0]}"`:""}>${a.map(x=>`<li>${txt(x)}</li>`).join("")}</${o}>`}
    else if(s[0]===">"){flush();const a=[];while(i<L.length&&L[i][0]===">")a.push(L[i++].replace(/^> ?/,""));h+=`<div class="say"><small>Say this first</small><p>${txt(a.join(" "))}</p></div>`}
    else{p.push(s.trim());i++}
  }
  flush();return h;
}
function parse(src){
  const L=src.replace(/\r/g,"").split("\n"),body=[],qs=[];let q=null,code=false;
  for(const l of L){
    if(l.startsWith("```"))code=!code;const m=!code&&l.match(/^\? (\w+)(\*?) (.*)/);
    if(m)qs.push(q={id:m[1],must:!!m[2],q:m[3],s:"",a:[],f:[],k:null,t:60});
    else if(!q)body.push(l);
    else if(code||l.startsWith("```"))q.a.push(l);
    else if(l.startsWith("= "))q.s+=(q.s?" ":"")+l.slice(2);
    else if(l.startsWith("+ ")){const[a,b]=l.slice(2).split(" :: ");q.f.push([a,b])}
    else if(l.startsWith("~ "))q.k=l.slice(2).split(/,\s*/);
    else if(l.startsWith("% "))q.t=+l.slice(2);
    else q.a.push(l);
  }
  for(const x of qs)x.a=x.a.join("\n").trim();return{body:body.join("\n").trim(),qs};
}
const seen={},load=id=>seen[id]||(seen[id]=fetch("lessons/"+id+".md").then(r=>{if(!r.ok)throw r.status;return r.text()}).then(parse).catch(e=>{delete seen[id];throw e}));
const all=()=>Promise.all(LESSONS.map(l=>load(l.id).then(x=>({...x,l})).catch(()=>({body:"",qs:[],l}))));

const answer=c=>(c.s?`<div class="short"><small class="t">Short answer</small><p>${txt(c.s)}</p></div>`:"")+`<div class="full">${c.s?'<small class="t">Full answer</small>':""}${md(c.a)}</div>`+words(c.k)+(c.f.length?`<dl class="fu">${c.f.map(f=>`<div><dt>${txt(f[0])}</dt><dd>${txt(f[1])}</dd></div>`).join("")}</dl>`:"");
const qa=(c,i)=>`<details class="qa" id="q-${c.id}"><summary><i class="dot" data-r="${c.id}"></i><span class="q">${i+1}. ${txt(c.q)}</span>${c.must?'<span class="st">Start here</span>':""}</summary><div class="ans">${answer(c)}${rate(c.id)}</div></details>`;
const KEYS='<p class="key"><span><i class="dot r2"></i>I can say it</span><span><i class="dot r1"></i>Shaky</span><span><i class="dot"></i>Not tried</span></p>';

/* ---- learn: the list, one lesson, search ---- */
$("#chapters").innerHTML=CHAPTERS.map(c=>`<section class="chap" id="c-${c.id}"><div class="chap-h"><h2>${c.t}</h2><p>${dur(c.lessons.reduce((a,l)=>a+l[3],0))}</p></div><p class="soft" style="margin-top:4px">${c.s}</p><ol class="line" style="--n:${c.lessons.length}">${c.lessons.map(l=>`<li data-l="${l[0]}"><a href="#${l[0]}">${l[1]}</a><small>${l[2]}</small></li>`).join("")}</ol></section>`).join("");
$("#menu").innerHTML=CHAPTERS.map(c=>`<details data-ch="${c.id}"><summary>${c.t}<small></small></summary><ol>${c.lessons.map(l=>`<li><a href="#${l[0]}"><i class="pip" data-p="${l[0]}"></i>${l[1]}</a></li>`).join("")}</ol></details>`).join("");
let here=null;
async function lesson(id){
  const l=LESSON[id],i=LESSONS.indexOf(l),a=LESSONS[i-1],b=LESSONS[i+1],box=$("#doc");here=id;
  const top=`<p class="crumb"><a href="#learn">Learn</a><span>/</span><a href="#${l.c.id}">${l.c.t}</a></p><h1>${l.t}</h1>`;
  for(const d of $$("#menu details"))if(d.dataset.ch===l.c.id)d.open=true;
  for(const x of $$("#menu a"))x.hash==="#"+id?x.setAttribute("aria-current","page"):x.removeAttribute("aria-current");
  box.innerHTML=top+'<p class="soft">Loading the lesson…</p>';$("#rail").innerHTML="";
  let x;try{x=await load(id)}catch{if(here===id)box.innerHTML=top+'<p>This lesson didn’t load. Check your connection.</p><p><button class="btn" id="again">Try again</button></p>';const g=$("#again");if(g)g.onclick=()=>lesson(id);return}
  if(here!==id)return;
  box.innerHTML=top+`<p class="lead">${l.s}. About ${l.m} minutes${x.qs.length?` with its ${x.qs.length} question${x.qs.length>1?"s":""}`:""}.</p>`+md(x.body)
    +(x.qs.length?`<section class="ask" id="questions"><h2>Now answer these</h2><p class="soft">Say your answer aloud first. Then open it and compare.</p><div class="tool">${KEYS}<button class="btn" data-all="qs">Open all answers</button></div><div id="qs">${x.qs.map(qa).join("")}</div></section>`:"")
    +`<div class="end"><label class="tick" for="read"><input type="checkbox" id="read" data-s="r.${id}"><span><b>I’ve learned this lesson</b></span></label><a href="#practise" data-sec="${l.c.id}">Practise ${l.c.t} with the timer</a></div><nav class="turn" aria-label="Next and previous">${a?`<a href="#${a.id}"><small>Previous</small>${a.t}</a>`:""}${b?`<a href="#${b.id}"><small>Next</small>${b.t}</a>`:""}</nav>`;
  $("#rail").innerHTML="<b>On this page</b>"+$$("h2",box).map(h=>`<button data-to="${h.id||"questions"}">${h.textContent}</button>`).join("");
  refresh();back();
}
async function revise(){
  const box=$("#rev");if(box.children.length)return;box.innerHTML='<p class="soft" style="margin-top:24px">Loading…</p>';const a=await all();
  $("#revnav").innerHTML=CHAPTERS.map(c=>`<button class="btn" data-to="rev-${c.id}">${c.t}</button>`).join("");
  box.innerHTML=CHAPTERS.map(c=>`<section class="chap" id="rev-${c.id}"><h2>${c.t}</h2><div class="revs">${a.filter(x=>x.l.c.id===c.id).map(x=>{const say=(x.body.match(/^(> .*\n?)+/m)||[""])[0].replace(/^> /gm,""),rec=(x.body.match(/^::recap\n([\s\S]*?)\n::$/m)||[,""])[1];return `<div><h3><i class="pip" data-p="${x.l.id}"></i><a href="#${x.l.id}">${x.l.t}</a></h3><p>${txt(say.trim())}</p>${md(rec)}</div>`}).join("")}</div></section>`).join("");
  refresh();
}
let index=null;
async function find(){
  const q=$("#find").value.trim().toLowerCase(),box=$("#found");if(q.length<2){box.hidden=true;return}
  if(!index){box.hidden=false;box.innerHTML="<p>Searching…</p>";index=[];for(const x of await all()){index.push({w:3,id:x.l.id,t:x.l.t,s:x.l.c.t+", lesson",b:x.l.t+" "+x.l.s});for(const c of x.qs)index.push({w:2,id:x.l.id,q:c.id,t:c.q,s:x.l.c.t+", question",b:c.q+" "+(c.k||[]).join(" ")});for(const m of x.body.matchAll(/^##+ (.*)$/gm))index.push({w:1,id:x.l.id,h:slug(m[1]),t:m[1].replace(/`/g,""),s:"In “"+x.l.t+"”",b:m[1]});index.push({w:0,id:x.l.id,t:x.l.t,s:"Mentioned in this lesson",b:x.body.replace(/^::dia[\s\S]*?^::$/gm,"")});for(const c of x.qs)index.push({w:0,id:x.l.id,q:c.id,t:c.q,s:x.l.c.t+", in an answer",b:c.s+" "+c.a+" "+c.f.join(" ")})}}
  const w=$("#find").value.trim().toLowerCase().split(/\s+/),hit=index.filter(e=>w.every(k=>e.b.toLowerCase().includes(k))).sort((a,b)=>b.w-a.w),out=[],had=new Set();
  for(const e of hit){const k=e.w?e.id+(e.q||e.h||""):e.id;if(had.has(k)||(!e.w&&[...had].some(x=>x.startsWith(e.id))))continue;had.add(k);out.push(e);if(out.length===8)break}
  box.hidden=false;box.innerHTML=out.map(e=>`<a href="#${e.id}" data-q="${e.q||""}" data-h="${e.h||""}" data-w="${e.w||e.q?"":esc(w.join(" "))}">${txt(e.t)}<small>${esc(e.s)}</small></a>`).join("")||"<p>Nothing found. Try one shorter word.</p>";
}
$("#find").addEventListener("input",()=>{clearTimeout(find.t);find.t=setTimeout(find,120)});
let aim=null;
$("#found").addEventListener("click",e=>{const a=e.target.closest("a");if(a)aim={q:a.dataset.q,h:a.dataset.h,w:a.dataset.w}});
/* after a lesson is drawn: go to the search hit, or to the place where the reader was before a reload */
const PLACE="study-at";
function back(){
  let y=null;if(aim){
    const w=(aim.w||"").split(" "),has=n=>w.every(k=>n.textContent.toLowerCase().includes(k)),near=()=>{const a=$$("#doc :is(p,li,tr,pre)").filter(n=>!n.closest(".ask"));return a.find(has)||a.find(n=>n.textContent.toLowerCase().includes(w[0]))};
    const e=aim.q?$("#q-"+aim.q):aim.h?document.getElementById(aim.h):aim.w?near():null,d=e&&e.closest("details");aim=null;if(d)d.open=true;if(e)e.scrollIntoView({block:e.matches("details,h2,h3")?"start":"center"});return;
  }
  try{y=JSON.parse(localStorage.getItem(PLACE));localStorage.removeItem(PLACE)}catch{}
  if(y&&y.h===location.hash&&Date.now()-y.t<120000){for(const i of y.o){const d=document.getElementById(i);if(d)d.open=true}scrollTo(0,y.y)}
}
addEventListener("pagehide",()=>{try{localStorage.setItem(PLACE,JSON.stringify({h:location.hash,y:scrollY,o:$$("#doc details[open]").map(d=>d.id).filter(Boolean),t:Date.now()}))}catch{}});

function refresh(){
  for(const i of $$("input[data-s]")){const on=!!val(i.dataset.s);i.checked=on;const t=i.closest(".task");if(t)t.classList.toggle("done",on)}
  for(const d of $$("[data-r]"))d.className="dot r"+val("c."+d.dataset.r);
  for(const d of $$("[data-p]"))d.className="pip r"+val("r."+d.dataset.p);
  for(const l of $$("li[data-l]"))l.classList.toggle("done",!!val("r."+l.dataset.l));
  for(const d of $$("#menu details")){const c=CHAPTERS.find(c=>c.id===d.dataset.ch);$("small",d).textContent=c.lessons.filter(l=>val("r."+l[0])).length+"/"+c.lessons.length}
  for(const b of $$("button[data-c]"))b.setAttribute("aria-pressed",String(val("c."+b.dataset.c)===+b.dataset.v));
  const read=LESSONS.filter(l=>val("r."+l.id)),rest=LESSONS.find(l=>!val("r."+l.id));
  $("#learned").innerHTML=(read.length?`${read.length} of ${LESSONS.length} lessons learned. `:`${LESSONS.length} lessons in ${CHAPTERS.length} chapters. Each one teaches the topic first and asks the questions after it. `)+(rest?`<a href="#${rest.id}">${read.length?"Continue with":"Start with"} “${rest.t}”</a>`:"");
  if(POOL){chips();count()}
}

/* ---- practise ---- */
const SECT={all:"Everything",shaky:"Shaky"};for(const c of CHAPTERS)SECT[c.id]=c.t;
let POOL=null,sect="all",cur=null,last=[],clock=null,ends=0;
const own=id=>LESSONS.find(l=>seenText[l.id]&&new RegExp("^::use .*\\b"+id+"\\b","m").test(seenText[l.id]));const seenText={};
async function pool(){
  if(POOL)return;const a=await all();for(const x of a)seenText[x.l.id]=x.body;
  const sec=(id,d)=>{const l=own(id);return l?l.c.id:d};
  POOL=[...a.flatMap(x=>x.qs.map(c=>({...c,sec:x.l.c.id,g:x.l.t,l:x.l.id}))),
    ...TRAPS.map((t,i)=>({id:t.id,sec:sec(t.id,"sql"),must:i<9,t:90,q:"What does this return?",code:`<div class="tabs2">${tables()}</div><pre>${paint(t.sql,"sql")}</pre>`,html:trapAns(t)})),
    ...OUTS.map((o,i)=>({id:o.id,sec:sec(o.id,"java"),must:i<6,t:45,q:"What does this print?",code:`<pre>${paint(o.code,"java")}</pre>`,html:outAns(o)})),
    ...WRITES.map(w=>({id:w.id,sec:"sql",long:1,t:240,g:"write the query on paper",q:w.t,code:`<div class="tabs2">${tables()}</div>`,html:writeAns(w)})),
    ...PROGRAMS.map(p=>({id:p.id,sec:"programs",long:1,t:480,g:"write it on paper, then dry run it",q:p.t,html:progAns(p)}))];
}
const inSect=s=>POOL.filter(c=>s==="all"?!c.long||val("c."+c.id)===1:s==="shaky"?val("c."+c.id)===1:c.sec===s);
function chips(){
  const box=$("#chips");if(!box.children.length)box.innerHTML=Object.entries(SECT).map(([k,t])=>`<button class="btn" data-sect="${k}">${t}</button>`).join("");
  for(const b of box.children){const k=b.dataset.sect;b.setAttribute("aria-pressed",String(k===sect));if(k==="shaky")b.textContent="Shaky ("+inSect(k).length+")"}
}
function pick(){
  const all=inSect(sect);let a=all.filter(c=>!last.includes(c.id));if(!a.length)a=all;
  const rank=c=>{const v=val("c."+c.id);return v===1?0:v===2?3:c.must?1:2},best=Math.min(...a.map(rank));
  a=a.filter(c=>rank(c)===best);return a[Math.floor(Math.random()*a.length)]||null;
}
const mmss=s=>Math.floor(s/60)+":"+String(s%60).padStart(2,"0");
function stopClock(){clearInterval(clock);clock=null;$("#pgo").textContent="Start the timer"}
function show(c){
  cur=c;stopClock();const n=!c;$("#pc").innerHTML="";$("#pans").hidden=$("#prate").hidden=true;$("#pk").classList.remove("over");
  for(const i of ["#pk","#pgo","#pshow","#pskip"])$(i).hidden=n;
  if(n){$("#pw").textContent="Shaky";$("#pq").textContent="Nothing is marked shaky. Pick another topic.";return}
  last=[c.id,...last].slice(0,8);$("#pw").textContent=SECT[c.sec]+(c.g?", "+c.g:"")+(val("c."+c.id)===1?". Shaky last time":"");
  $("#pq").innerHTML=txt(c.q);$("#pc").innerHTML=c.code||"";$("#pt").textContent=mmss(c.t||45);$("#pb").style.width="100%";$("#pgo").hidden=false;$("#pshow").hidden=false;
}
function tick(){
  const len=cur.t||45,leftS=Math.ceil((ends-Date.now())/1000);
  $("#pt").textContent=leftS>=0?mmss(leftS):"+"+mmss(-leftS);$("#pb").style.width=Math.max(0,Math.min(100,leftS/len*100))+"%";
  if(leftS<=0){$("#pk").classList.add("over");$("#pb").style.width="100%"}if(leftS<-90)stopClock();
}
function go(){if(clock)return stopClock();ends=Date.now()+(cur.t||45)*1000;$("#pk").classList.remove("over");$("#pgo").textContent="Stop";clock=setInterval(tick,250);tick()}
function reveal(){stopClock();const c=cur;$("#pans").innerHTML=`<div class="ans">${c.html?c.html+words(c.k):answer(c)}${c.l?`<p style="margin-top:18px"><a href="#${c.l}">Read the lesson “${esc(LESSON[c.l].t)}”</a></p>`:""}</div>`;$("#pans").hidden=$("#prate").hidden=false;$("#pgo").hidden=$("#pshow").hidden=true}
function count(){const n=val("n."+today);$("#pn").textContent=n?n+" answered today."+(n>=10?" That’s your ten.":""):""}
$("#chips").addEventListener("click",e=>{const b=e.target.closest("[data-sect]");if(!b)return;sect=b.dataset.sect;last=[];chips();show(pick())});
$("#pgo").onclick=go;$("#pshow").onclick=reveal;$("#pskip").onclick=()=>show(pick());
$("#prate").onclick=e=>{const v=+e.target.dataset.v;if(!v||!cur)return;const n=val("n."+today)+1;save("c."+cur.id,v);save("n."+today,n);show(pick())};

/* ---- pages and events ---- */
const VIEWS=["learn","practise","revise"];
async function open(){
  const h=location.hash.slice(1);const ch=CHAPTERS.find(c=>c.id===h),v=LESSON[h]?"lesson":ch?"learn":VIEWS.includes(h)?h:"learn";
  for(const s of $$(".view"))s.hidden=s.id!=="v-"+v;
  for(const a of $$(".tabs a")){const on=a.hash==="#"+(v==="lesson"?"learn":v);on?a.setAttribute("aria-current","page"):a.removeAttribute("aria-current");if(on)a.parentNode.scrollTo({left:a.offsetLeft-a.parentNode.offsetLeft-60})}
  scrollTo(0,0);document.title=(LESSON[h]?LESSON[h].t+" – ":"")+"Java, SQL and computer science for interviews";
  if(v==="lesson")return lesson(h);here=null;
  if(ch)$("#c-"+h).scrollIntoView();
  if(v==="revise")revise();
  if(v==="practise"){if(!POOL){$("#pq").textContent="Loading the questions…";await pool()}chips();count();if(!cur||inSect(sect).every(c=>c.id!==cur.id))show(pick())}
}
addEventListener("hashchange",open);
document.addEventListener("change",e=>{const i=e.target;if(i.dataset.s)save(i.dataset.s,i.checked?1:0);});
document.addEventListener("click",async e=>{
  const p=e.target.closest("a[data-sec]");if(p)sect=p.dataset.sec;
  const b=e.target.closest("button");if(!b)return;
  if(b.dataset.to)document.getElementById(b.dataset.to).scrollIntoView();
  if(b.dataset.c){const k="c."+b.dataset.c,v=+b.dataset.v;save(k,val(k)===v?0:v)}
  if(b.dataset.all){const d=$$("details",$("#"+b.dataset.all)),on=d.some(x=>!x.open);d.forEach(x=>x.open=on);b.textContent=on?"Close all answers":"Open all answers"}
});
refresh();open();
}

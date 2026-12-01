import { api } from "../model/api.js";

export function toast(message) {
  let region = document.querySelector(".toast-region");
  if (!region) { region=document.createElement("div");region.className="toast-region";document.body.append(region); }
  const item=document.createElement("div");item.className="toast";item.textContent=message;region.append(item);
  setTimeout(()=>item.remove(),3500);
}
export function el(tag,className,text) {
  const node=document.createElement(tag);if(className)node.className=className;if(text!=null)node.textContent=text;return node;
}
export function openModal(title, fields, submitText="Save") {
  return new Promise(resolve=>{
    const backdrop=el("div","modal-backdrop open");
    const modal=el("section","modal");
    modal.append(el("h2","",title));
    const form=el("form","modal-form");
    fields.forEach(field=>{
      const label=el("label","",field.label);
      const input=field.tag==="textarea"?el("textarea",""):el(field.tag||"input","");
      if(input.tagName==="INPUT") input.type=field.type||"text";
      input.name=field.name;input.required=field.required!==false;
      if(field.value!=null)input.value=field.value;
      if(field.placeholder)input.placeholder=field.placeholder;
      if(field.options)field.options.forEach(o=>{const opt=document.createElement("option");opt.value=o.value;opt.textContent=o.label;input.append(opt)});
      label.append(input);form.append(label);
    });
    const actions=el("div","modal-actions");const cancel=el("button","","Cancel");cancel.type="button";
    const submit=el("button","",""+submitText);submit.type="submit";actions.append(cancel,submit);form.append(actions);modal.append(form);backdrop.append(modal);document.body.append(backdrop);
    cancel.onclick=()=>{backdrop.remove();resolve(null)};
    form.onsubmit=e=>{e.preventDefault();const data=Object.fromEntries(new FormData(form));backdrop.remove();resolve(data)};
  });
}
export function confirmAction(title,message,confirmText="Confirm") {
  return new Promise(resolve=>{
    const backdrop=el("div","modal-backdrop open");const modal=el("section","modal");
    modal.append(el("p","","CONFIRM ACTION"));modal.append(el("h2","",title));modal.append(el("p","",message));
    const actions=el("div","modal-actions");const cancel=el("button","","Cancel");const confirm=el("button","",""+confirmText);
    cancel.onclick=()=>{backdrop.remove();resolve(false)};confirm.onclick=()=>{backdrop.remove();resolve(true)};
    actions.append(cancel,confirm);modal.append(actions);backdrop.append(modal);document.body.append(backdrop);
  });
}
export async function guard(expectedRole) {
  try {
    const me = await api("/api/me");
    const required = {freelancer:"FREELANCER",client:"CLIENT",admin:"ADMINISTRATOR"}[expectedRole];
    if (me.role !== required) {
      location.assign(me.dashboard);
      return [];
    }
    if (expectedRole === "admin") { document.body.dataset.loaded="true"; return []; }
    const gigs=await api("/api/me/gigs");
    const roleName=expectedRole.toLowerCase();
    document.body.dataset.loaded="true";
    return gigs;
  } catch(ex) {
    if (ex.message.includes("403") || ex.message.toLowerCase().includes("auth")) location.assign("/?auth=required");
    throw ex;
  }
}
export function gigCard(gig) {
  const row=el("div","gig-row");
  const main=el("div");main.append(el("h3","",gig.title));main.append(el("p","",gig.description||""));
  row.append(main,rowField("REWARD",`${gig.budget||gig.budgetTokens||0} tokens`),rowField("DEADLINE",gig.deadline?String(gig.deadline).slice(0,10):"No deadline"),el("span","status "+(gig.status||"OPEN"),gig.status||"OPEN"));
  return row;
}
function rowField(label,value){const n=el("p");n.append(el("span","",""+label+" · "),document.createTextNode(value));return n}

/* ---------- Feed helpers (gig feed + talent feed) ---------- */
export function debounce(fn,ms=300){let t;return(...args)=>{clearTimeout(t);t=setTimeout(()=>fn(...args),ms)}}
export function initials(name){return String(name||"?").split(/\s+/).filter(Boolean).slice(0,2).map(p=>p[0].toUpperCase()).join("")||"?"}
export function money(value){const n=Number(value||0);return n.toLocaleString(undefined,{maximumFractionDigits:2})}
export function relativeDeadline(value){
  if(!value)return "No deadline";
  const days=Math.ceil((new Date(value)-new Date())/86400000);
  if(days<0)return "Closed";if(days===0)return "Due today";if(days===1)return "Due tomorrow";
  return `Due in ${days} days`;
}
export function localIso(date){const p=n=>String(n).padStart(2,"0");return `${date.getFullYear()}-${p(date.getMonth()+1)}-${p(date.getDate())}T${p(date.getHours())}:${p(date.getMinutes())}:00`}
export function chip(text,extra=""){return el("span",("chip "+extra).trim(),text)}

/**
 * Builds a filter toolbar. fields: [{name,type:"search"|"select"|"number",label,placeholder,options:[{value,label}]}]
 * onChange(values) fires (debounced for text) whenever a filter changes. Returns {node, values(), reset()}.
 */
export function filterBar(fields,onChange){
  const bar=el("form","feed-toolbar");bar.setAttribute("role","search");bar.onsubmit=e=>e.preventDefault();
  const fire=()=>onChange(values());const slow=debounce(fire,300);
  fields.forEach(f=>{
    const wrap=el("label","feed-field"+(f.type==="search"?" feed-field--search":""));
    wrap.append(el("span","",f.label));
    let input;
    if(f.type==="select"){input=el("select");(f.options||[]).forEach(o=>{const opt=el("option","",o.label);opt.value=o.value;input.append(opt)});input.onchange=fire}
    else{input=el("input");input.type=f.type==="number"?"number":"search";if(f.type==="number"){input.min="0";input.step=f.step||"1"}input.placeholder=f.placeholder||"";input.oninput=slow}
    input.name=f.name;wrap.append(input);bar.append(wrap);
  });
  const clear=el("button","feed-clear","Clear");clear.type="button";
  clear.onclick=()=>{bar.reset();fire()};bar.append(clear);
  function values(){return Object.fromEntries([...new FormData(bar)].filter(([,v])=>String(v).trim()!==""))}
  return {node:bar,values,reset:()=>bar.reset()};
}
export function feedStatus(text){return el("p","feed-count",text)}

/* ---------- Portfolio / reviews rendering (freelancer Projects tab + client profile panel) ---------- */
export function stars(rating){
  const r=Math.round(Number(rating||0));
  return "★".repeat(r)+"☆".repeat(Math.max(0,5-r));
}
export function ratingLine(rating,count){
  if(!count)return "No reviews yet";
  return `${stars(rating)} ${Number(rating).toFixed(1)} · ${count} review${count===1?"":"s"}`;
}
function safeLink(url){return /^https?:\/\//i.test(url||"")?url:null}
export function projectCard(p,actions){
  const card=el("article","project-card");
  const head=el("div","project-head");
  head.append(el("h4","",p.title));
  if(p.completedOn)head.append(el("span","project-date",new Date(p.completedOn+"T00:00:00").toLocaleDateString(undefined,{month:"short",year:"numeric"})));
  card.append(head);
  if(p.description)card.append(el("p","project-desc",p.description));
  if(p.tech?.length){const t=el("div","chips");p.tech.forEach(x=>t.append(chip(x)));card.append(t)}
  const foot=el("div","project-foot");
  const link=safeLink(p.projectUrl);
  if(link){const a=el("a","project-link","View project ↗");a.href=link;a.target="_blank";a.rel="noopener noreferrer";foot.append(a)}
  if(actions)foot.append(actions);
  if(foot.children.length)card.append(foot);
  return card;
}
export function reviewItem(r){
  const item=el("article","review-item");
  const head=el("div","review-head");
  head.append(el("span","review-stars",stars(r.rating)),el("span","review-meta",`Verified client · ${r.gigTitle||"Gig"} · ${String(r.createdAt||"").slice(0,10)}`));
  item.append(head);
  item.append(el("p","review-text",r.comment||"No written feedback."));
  return item;
}
export function completedGigItem(g){
  const row=el("div","done-gig");
  row.append(el("span","done-check","✓"),el("span","done-title",g.title),el("span","done-meta",`${money(g.budget)} tokens`));
  return row;
}
export function timeAgo(value){
  if(!value)return "";
  const s=Math.max(0,(Date.now()-new Date(value).getTime())/1000);
  if(s<60)return "just now";if(s<3600)return `${Math.floor(s/60)}m ago`;
  if(s<86400)return `${Math.floor(s/3600)}h ago`;if(s<604800)return `${Math.floor(s/86400)}d ago`;
  return String(value).slice(0,10);
}
export function statusLabel(status){return String(status||"").replace(/_/g," ")}

/* ---------- Generic large modal (board, contract, dispute review) ---------- */
export function bigModal(className){
  const backdrop=el("div","modal-backdrop open");
  const modal=el("section",`modal ${className}`);modal.setAttribute("role","dialog");modal.setAttribute("aria-modal","true");
  const close=el("button","drawer-close","×");close.type="button";close.setAttribute("aria-label","Close");
  modal.append(close);backdrop.append(modal);document.body.append(backdrop);
  const onKey=e=>{if(e.key==="Escape")dismiss()};
  function dismiss(){document.removeEventListener("keydown",onKey);backdrop.remove()}
  document.addEventListener("keydown",onKey);
  close.onclick=dismiss;backdrop.onclick=e=>{if(e.target===backdrop)dismiss()};
  return {modal,close,dismiss};
}

/* ---------- Notifications bell ---------- */
const NOTE_ICONS={NEW_APPLICATION:"✉",HIRE_REQUEST:"★",HIRED:"✓",HIRE_ACCEPTED:"✓",HIRE_DECLINED:"✕",WORK_SUBMITTED:"⇪",WORK_APPROVED:"₮",NEW_REVIEW:"★",BOARD_CARD:"▤",DISPUTE_OPENED:"!",DISPUTE_ESCALATED:"!",DISPUTE_RESOLVED:"⚖",NEW_CLIENT_REVIEW:"★",GIG_REMOVED:"✕",PAYMENT_UPDATED:"₮",PASSWORD_HELP:"🔑",TOKEN_REQUEST:"₮",TOKENS_APPROVED:"₮",TOKENS_REJECTED:"✕",WALLET_ADJUSTED:"₮",PASSWORD_REQUEST:"🔑",PASSWORD_ALERT:"🔑"};
export function mountNotifications(onOpen){
  const header=document.querySelector(".dash-header");if(!header)return;
  const wrap=el("div","notify");
  const bell=el("button","notify-bell");bell.type="button";bell.setAttribute("aria-label","Notifications");bell.setAttribute("aria-expanded","false");
  bell.append(el("span","notify-icon","🔔"));const badge=el("span","notify-badge","");badge.hidden=true;bell.append(badge);
  const panel=el("div","notify-panel");panel.hidden=true;
  wrap.append(bell,panel);
  header.insertBefore(wrap,header.querySelector(".wallet-chip"));
  let items=[];
  async function refresh(){
    try{const inbox=await api("/api/notifications");items=inbox.items||[];badge.hidden=!inbox.unread;badge.textContent=inbox.unread>9?"9+":String(inbox.unread);if(!panel.hidden)paint()}catch(e){/* signed out or table missing */}
  }
  function paint(){
    panel.replaceChildren();
    const head=el("div","notify-head");head.append(el("strong","","Notifications"));panel.append(head);
    if(!items.length){panel.append(el("p","notify-empty","You're all caught up."));return}
    items.forEach(n=>{
      const item=el("button","notify-item"+(n.read?"":" unread"));item.type="button";
      item.append(el("span","notify-type",NOTE_ICONS[n.type]||"•"));
      const text=el("span","notify-text");text.append(el("span","",n.message),el("small","",timeAgo(n.createdAt)));
      item.append(text);
      item.onclick=()=>{toggle(false);onOpen?.(n)};
      panel.append(item);
    });
  }
  async function toggle(open){
    panel.hidden=!open;bell.setAttribute("aria-expanded",String(open));
    if(open){paint();if(!badge.hidden){badge.hidden=true;try{await api("/api/notifications/read",{method:"POST"})}catch(e){}}}
  }
  bell.onclick=e=>{e.stopPropagation();toggle(panel.hidden)};
  document.addEventListener("click",e=>{if(!wrap.contains(e.target))toggle(false)});
  document.addEventListener("keydown",e=>{if(e.key==="Escape"&&!panel.hidden)toggle(false)});
  refresh();setInterval(refresh,30000);
  return {refresh};
}

/* ---------- To do / Doing / Done board ---------- */
const COLUMNS=[["TODO","To do"],["DOING","Doing"],["DONE","Done"]];
export async function openBoard(gigId){
  const {modal,close}=bigModal("board-modal");
  modal.append(el("p","feed-count","Loading board…"));
  async function render(){
    let board,loadError=null;
    try{board=await api(`/api/gigs/${gigId}/board`)}
    catch(e){
      // Still show the To do / Doing / Done layout; explain why it can't be used yet.
      loadError=e.message;
      board={gigTitle:"Project board",gigStatus:"",editable:false,currentUserId:0,cards:[]};
    }
    const head=el("div","board-head");
    const titles=el("div");titles.append(el("p","board-kicker","PROJECT BOARD"),el("h2","",board.gigTitle));
    head.append(titles);
    if(board.gigStatus)head.append(el("span","status "+board.gigStatus,statusLabel(board.gigStatus)));
    const nodes=[close,head];
    if(loadError){
      const notice=el("div","board-notice");notice.setAttribute("role","alert");
      notice.append(el("strong","","The board couldn't load. "),document.createTextNode(loadError));
      const retry=el("button","small-button","Try again");retry.type="button";retry.onclick=render;notice.append(retry);
      nodes.push(notice);
    }else if(board.editable){
      const add=el("form","board-add");
      const input=el("input");input.placeholder="Add a task for this project…";input.maxLength=200;input.setAttribute("aria-label","New task");
      const btn=el("button","feed-action","Add task");btn.type="submit";
      add.append(input,btn);
      add.onsubmit=async e=>{e.preventDefault();const t=input.value.trim();if(!t)return;btn.disabled=true;try{await api(`/api/gigs/${gigId}/board/cards`,{method:"POST",body:JSON.stringify({title:t})});await render()}catch(err){toast(err.message);btn.disabled=false}};
      nodes.push(add,el("p","board-hint","Drag cards between columns or use the arrows. Only the person who added a card can remove it."));
    }else nodes.push(el("p","board-hint","This board is read-only because the project is "+(statusLabel(board.gigStatus).toLowerCase()||"not active")+"."));
    const cols=el("div","board-columns");
    COLUMNS.forEach(([key,label],ci)=>{
      const col=el("section","board-col");col.dataset.status=key;
      const cards=board.cards.filter(c=>c.status===key);
      const h=el("div","board-col-head");h.append(el("h3","",label),el("span","board-count",String(cards.length)));
      const list=el("div","board-list");
      cards.forEach(c=>{
        const card=el("article","board-card");card.draggable=board.editable;card.dataset.id=c.cardId;
        card.append(el("p","board-card-title",c.title));
        const meta=el("div","board-card-meta");
        meta.append(el("span","",c.createdBy===board.currentUserId?"Added by you":`Added by ${c.createdByName}`));
        if(board.editable){
          const tools=el("div","board-tools");
          const move=async status=>{try{await api(`/api/gigs/${gigId}/board/cards/${c.cardId}`,{method:"PATCH",body:JSON.stringify({status})});await render()}catch(err){toast(err.message)}};
          if(ci>0){const l=el("button","board-tool","←");l.type="button";l.title=`Move to ${COLUMNS[ci-1][1]}`;l.setAttribute("aria-label",l.title);l.onclick=()=>move(COLUMNS[ci-1][0]);tools.append(l)}
          if(ci<2){const r=el("button","board-tool","→");r.type="button";r.title=`Move to ${COLUMNS[ci+1][1]}`;r.setAttribute("aria-label",r.title);r.onclick=()=>move(COLUMNS[ci+1][0]);tools.append(r)}
          if(c.createdBy===board.currentUserId){
            const del=el("button","board-tool danger","✕");del.type="button";del.title="Remove card";del.setAttribute("aria-label","Remove card");
            del.onclick=async()=>{if(await confirmAction("Remove this card?",`"${c.title}" will be removed from the board.`,"Remove")){try{await api(`/api/gigs/${gigId}/board/cards/${c.cardId}`,{method:"DELETE"});await render()}catch(err){toast(err.message)}}};
            tools.append(del);
          }
          meta.append(tools);
          card.ondragstart=e=>{e.dataTransfer.setData("text/plain",String(c.cardId));card.classList.add("dragging")};
          card.ondragend=()=>card.classList.remove("dragging");
        }
        card.append(meta);list.append(card);
      });
      if(!cards.length)list.append(el("p","board-empty","Nothing here yet"));
      if(board.editable){
        col.ondragover=e=>{e.preventDefault();col.classList.add("drop")};
        col.ondragleave=()=>col.classList.remove("drop");
        col.ondrop=async e=>{e.preventDefault();col.classList.remove("drop");const id=e.dataTransfer.getData("text/plain");if(!id)return;try{await api(`/api/gigs/${gigId}/board/cards/${id}`,{method:"PATCH",body:JSON.stringify({status:key})});await render()}catch(err){toast(err.message)}};
      }
      col.append(h,list);cols.append(col);
    });
    nodes.push(cols);
    modal.replaceChildren(...nodes);
    modal.querySelector(".board-add input")?.focus();
  }
  render();
}

/* ---------- Payments: project blocks + contract ---------- */
const PAY_LABEL={PAID:"Paid",AWAITING_PAYMENT:"Awaiting payment",FROZEN:"Frozen (dispute)",REFUNDED:"Refunded"};
function paymentStatusOf(g){return g.status==="COMPLETED"?"PAID":g.status==="DISPUTED"?"FROZEN":"AWAITING_PAYMENT"}
export function renderPayments(container,gigs,{role,onPay}){
  const projects=gigs.filter(g=>g.assignedFreelancerId&&["IN_PROGRESS","SUBMITTED","DISPUTED","COMPLETED"].includes(g.status));
  const paid=projects.filter(g=>g.status==="COMPLETED").reduce((s,g)=>s+Number(g.budget||0),0);
  const due=projects.filter(g=>g.status!=="COMPLETED").reduce((s,g)=>s+Number(g.budget||0),0);
  const summary=el("div","stat-grid pay-summary");
  [[role==="client"?"PAID OUT":"EARNED",`${money(paid)} tokens`],[role==="client"?"HELD IN ESCROW":"AWAITING PAYMENT",`${money(due)} tokens`],["PROJECTS",String(projects.length)]]
    .forEach(([l,v])=>{const c=el("div","stat-card");c.append(el("span","",l),el("strong","",v));summary.append(c)});
  const head=el("div","feed-head");head.append(el("h2","","Project payments"),feedStatus("Open a project to see its contract"));
  const grid=el("div","feed-grid");
  projects.forEach((g,i)=>{
    const status=paymentStatusOf(g);
    const card=el("article","feed-card pay-card");card.style.setProperty("--i",i%12);card.tabIndex=0;card.setAttribute("role","button");
    const top=el("div","feed-card-top");top.append(el("span","feed-reward",`${money(g.budget)} tokens`),el("span",`pay-status ${status}`,PAY_LABEL[status]));
    const body=el("div","feed-card-body");body.append(el("h3","",g.title),el("p","",g.description||"Campus project"));
    const foot=el("div","feed-card-foot");foot.append(el("span","feed-meta",`Project ${statusLabel(g.status).toLowerCase()}`),el("span","feed-link","View contract →"));
    card.append(top,body,foot);
    const open=()=>openContract(g.gigId,{role,onPay});
    card.onclick=open;card.onkeydown=e=>{if(e.key==="Enter"||e.key===" "){e.preventDefault();open()}};
    grid.append(card);
  });
  if(!projects.length){const s=el("div","empty feed-empty");const b=el("b","");b.setAttribute("aria-hidden","true");s.append(b,el("p","",role==="client"?"Payments appear once you hire a freelancer.":"Payments appear once a client hires you."));grid.append(s)}
  container.append(summary,head,grid);
}
export async function openContract(gigId,{role,onPay}={}){
  const {modal,close,dismiss}=bigModal("contract-modal");
  modal.append(el("p","feed-count","Loading contract…"));
  let c;
  try{c=await api(`/api/gigs/${gigId}/contract`)}catch(e){modal.replaceChildren(close,el("p","feed-count",e.message));return}
  const head=el("div","board-head");
  const t=el("div");t.append(el("p","board-kicker","CONTRACT"),el("h2","",c.title));
  head.append(t,el("span",`pay-status ${c.paymentStatus}`,PAY_LABEL[c.paymentStatus]||c.paymentStatus));
  const parties=el("div","contract-parties");
  [["Client",c.clientName,c.clientEmail],["Freelancer",c.freelancerName,c.freelancerEmail]].forEach(([r,n,mail])=>{
    const p=el("div","contract-party");p.append(el("span","contract-label",r),el("strong","",n));
    if(mail){const a=el("a","contract-mail",mail);a.href=`mailto:${mail}`;p.append(a)}
    parties.append(p);
  });
  const terms=el("dl","contract-terms");
  [["Amount",`${money(c.amount)} tokens`],["Payment",PAY_LABEL[c.paymentStatus]||c.paymentStatus],["Project status",statusLabel(c.gigStatus)],["Deadline",String(c.deadline||"").slice(0,10)],["Started",String(c.createdAt||"").slice(0,10)]]
    .forEach(([k,v])=>terms.append(el("dt","",k),el("dd","",v)));
  const note=el("p","board-hint",c.paymentStatus==="PAID"?"The client released this payment to the freelancer.":
    c.paymentStatus==="FROZEN"?"Payment is frozen while an administrator reviews the dispute.":
    "The amount is held safely in escrow and is paid to the freelancer once the client approves the work.");
  const nodes=[close,head,parties,terms,note];
  if(c.description)nodes.splice(2,0,el("p","drawer-bio",c.description));
  if(role==="client"&&c.gigStatus==="SUBMITTED"&&onPay){
    const pay=el("button","feed-action",`Pay freelancer ${money(c.amount)} tokens`);pay.type="button";
    pay.onclick=async()=>{if(await onPay({gigId:c.gigId,title:c.title,budget:c.amount}))dismiss()};
    nodes.push(pay);
  }
  const board=el("button","small-button","Open project board");board.type="button";board.onclick=()=>{dismiss();openBoard(gigId)};
  nodes.push(board);
  modal.replaceChildren(...nodes);
}

/* ---------- Disputes ---------- */
export const OUTCOME_LABEL={RELEASE:"Released to freelancer",REFUND:"Refunded to client",SPLIT:"Split",DISMISSED:"Dismissed · payment unfrozen"};
export async function openDispute(gig,after){
  const d=await openModal("Open a dispute",[{name:"reason",label:`What went wrong with "${gig.title}"?`,tag:"textarea",required:true,placeholder:"Describe the problem clearly so an admin can help"}],"Review dispute");
  if(!d)return false;
  if(!await confirmAction("Open this dispute?",`The ${money(gig.budget)} token payment for "${gig.title}" will be frozen until an administrator resolves it. The other person will be notified.`,"Open dispute"))return false;
  try{await api(`/api/gigs/${gig.gigId}/dispute`,{method:"POST",body:JSON.stringify({reason:d.reason})});toast("Dispute opened");await after?.();return true}catch(e){toast(e.message);return false}
}
export async function renderDisputes(container){
  const head=el("div","feed-head");head.append(el("h2","","Your disputes"),feedStatus("Open a dispute from an active project"));
  container.append(head);
  let list;
  try{list=await api("/api/disputes/mine")}catch(e){container.append(feedStatus(e.message));return}
  if(!list.length){const s=el("div","empty feed-empty");const b=el("b","");b.setAttribute("aria-hidden","true");s.append(b,el("p","","No disputes. Hopefully it stays that way!"));container.append(s);return}
  const wrap=el("div","dispute-list");
  list.forEach(d=>{
    const card=el("article","dispute-card");
    const top=el("div","feed-card-top");top.append(el("h3","",d.gigTitle),el("span","status "+(d.status==="OPEN"?"DISPUTED":"COMPLETED"),d.status==="OPEN"?"OPEN":"RESOLVED"));
    card.append(top,el("p","feed-meta",`Opened by ${d.raisedByName} · ${String(d.createdAt).slice(0,10)}`),el("p","dispute-reason",d.reason));
    if(d.resolutionType){
      const o=el("p","dispute-outcome");
      o.append(el("span",`outcome-badge ${d.resolutionType}`,OUTCOME_LABEL[d.resolutionType]||d.resolutionType));
      if(d.resolutionType!=="DISMISSED")o.append(el("span","",`Freelancer got ${money(d.freelancerAmount)} tokens`),el("span","",`Client got ${money(d.clientAmount)} tokens`));
      card.append(o);
    }
    if(d.resolutionNotes)card.append(el("p","dispute-resolution",`Admin decision: ${d.resolutionNotes}`));
    if(d.status==="OPEN"){
      const ask=el("button","feed-action","Request admin resolution");ask.type="button";
      ask.onclick=async()=>{
        const m=await openModal("Ask an admin to resolve",[{name:"note",label:"Anything the admin should know? (optional)",tag:"textarea",required:false}],"Review request");
        if(!m)return;
        if(!await confirmAction("Send to an administrator?",`An admin will be notified to review the dispute on "${d.gigTitle}".`,"Send request"))return;
        try{await api(`/api/disputes/${d.disputeId}/request-resolution`,{method:"POST",body:JSON.stringify({note:m.note})});toast("An administrator has been notified");ask.textContent="Admin notified ✓";ask.disabled=true}catch(e){toast(e.message)}
      };
      card.append(ask);
    }
    wrap.append(card);
  });
  container.append(wrap);
}

/* ---------- Profile photos ---------- */
let photoVersions=null;let photoLoad=null;
/** userId -> version for everyone with a photo; avoids requesting photos that don't exist. */
export function loadPhotoVersions(force){
  if(force||!photoLoad)photoLoad=api("/api/users/photos").then(v=>(photoVersions=v||{})).catch(()=>(photoVersions={}));
  return photoLoad;
}
/** Initials that turn into the user's photo once it loads. className sets the size/shape. */
export function avatar(userId,name,className="chat-avatar"){
  const box=el("span",`${className} has-avatar`,initials(name));
  box.setAttribute("aria-hidden","true");
  const apply=()=>{
    const v=photoVersions?.[userId];if(!v)return;
    const img=el("img");img.alt="";img.decoding="async";img.src=`/api/users/${userId}/photo?v=${v}`;
    img.onload=()=>box.replaceChildren(img);
  };
  if(photoVersions)apply();else loadPhotoVersions().then(apply);
  return box;
}
/** Center-crops and shrinks an image file to a square JPEG data URL (keeps uploads small). */
function squareJpeg(file,size=320){
  return new Promise((resolve,reject)=>{
    const url=URL.createObjectURL(file);const img=new Image();
    img.onload=()=>{
      const side=Math.min(img.naturalWidth,img.naturalHeight);
      const canvas=document.createElement("canvas");canvas.width=size;canvas.height=size;
      const g=canvas.getContext("2d");g.fillStyle="#fff";g.fillRect(0,0,size,size);
      g.drawImage(img,(img.naturalWidth-side)/2,(img.naturalHeight-side)/2,side,side,0,0,size,size);
      URL.revokeObjectURL(url);resolve(canvas.toDataURL("image/jpeg",0.86));
    };
    img.onerror=()=>{URL.revokeObjectURL(url);reject(new Error("That file couldn't be opened as an image"))};
    img.src=url;
  });
}
/** Upload / change / remove your own profile photo. */
export async function openPhotoEditor(me,{onChange}={}){
  await loadPhotoVersions();
  const has=!!photoVersions?.[me.userId];
  const backdrop=el("div","modal-backdrop open");const modal=el("section","modal photo-modal");
  modal.append(el("p","","PROFILE PHOTO"),el("h2","",has?"Change your photo":"Add a profile photo"));
  const preview=el("div","photo-preview");preview.append(avatar(me.userId,me.fullName,"photo-preview-avatar"));
  const input=el("input");input.type="file";input.accept="image/jpeg,image/png,image/webp";input.className="photo-file";input.id="photo-file";
  const pick=el("label","small-button photo-pick","Choose a photo");pick.htmlFor="photo-file";
  const hint=el("p","board-hint","JPG, PNG or WebP. It's cropped to a square and shrunk before uploading. Everyone you work with sees it.");
  const error=el("p","form-error");error.setAttribute("role","alert");
  const actions=el("div","modal-actions");
  const cancel=el("button","","Cancel");cancel.type="button";
  const remove=el("button","","Remove photo");remove.type="button";remove.hidden=!has;
  const save=el("button","","Save photo");save.type="button";save.disabled=true;
  actions.append(cancel,remove,save);
  modal.append(preview,input,pick,hint,error,actions);backdrop.append(modal);document.body.append(backdrop);
  const close=()=>{document.removeEventListener("keydown",onKey);backdrop.remove()};
  const onKey=e=>{if(e.key==="Escape")close()};document.addEventListener("keydown",onKey);
  cancel.onclick=close;backdrop.onclick=e=>{if(e.target===backdrop)close()};
  let dataUrl=null;
  input.onchange=async()=>{
    error.textContent="";const file=input.files[0];if(!file)return;
    if(!/^image\/(jpeg|png|webp)$/.test(file.type)){error.textContent="Choose a JPG, PNG or WebP image.";return}
    if(file.size>15*1024*1024){error.textContent="That image is over 15 MB. Choose a smaller one.";return}
    try{dataUrl=await squareJpeg(file);const img=el("img");img.src=dataUrl;img.alt="New photo preview";const box=el("span","photo-preview-avatar has-avatar");box.append(img);preview.replaceChildren(box);save.disabled=false;pick.textContent="Choose a different photo"}
    catch(e){error.textContent=e.message}
  };
  save.onclick=async()=>{
    if(!dataUrl)return;save.disabled=true;
    try{await api("/api/me/photo",{method:"PUT",body:JSON.stringify({image:dataUrl})});await loadPhotoVersions(true);toast("Profile photo saved");close();onChange?.()}
    catch(e){error.textContent=e.message;save.disabled=false}
  };
  remove.onclick=async()=>{
    if(!await confirmAction("Remove your photo?","Your initials will show instead.","Remove photo"))return;
    try{await api("/api/me/photo",{method:"DELETE"});await loadPhotoVersions(true);toast("Photo removed");close();onChange?.()}catch(e){error.textContent=e.message}
  };
}
/** A round avatar button in the header that opens the photo editor (all roles). */
export function mountProfileChip(me){
  const header=document.querySelector(".dash-header");if(!header||!me)return;
  let chip=header.querySelector(".profile-chip");
  if(!chip){chip=el("button","profile-chip");chip.type="button";header.insertBefore(chip,header.querySelector(".wallet-chip"))}
  chip.title="Your profile photo";chip.setAttribute("aria-label",`${me.fullName}: change profile photo`);
  const paint=()=>chip.replaceChildren(avatar(me.userId,me.fullName,"profile-chip-avatar"));
  paint();
  chip.onclick=()=>openPhotoEditor(me,{onChange:paint});
}

/* ---------- Freelancer resume (PDF) ---------- */
function fileSize(bytes){return bytes>=1048576?`${(bytes/1048576).toFixed(1)} MB`:`${Math.max(1,Math.round(bytes/1024))} KB`}
/**
 * A "Resume" section showing a freelancer's PDF inline. editable: the freelancer's own view, with
 * upload / replace / remove. Returns the section element; it fills itself in asynchronously.
 */
export function resumeSection(freelancerId,{editable=false}={}){
  const s=section("Resume");
  const count=s.querySelector(".showcase-head");
  const body=el("div","resume-body");s.append(body);
  const status=el("span","feed-count","Loading…");count.append(status);
  async function render(){
    let info;
    try{info=await api(`/api/freelancers/${freelancerId}/resume/info`)}catch(e){status.textContent=e.message;body.replaceChildren();return}
    body.replaceChildren();
    const actions=el("div","resume-actions");
    if(info.hasResume){
      status.textContent=`${info.fileName} · ${fileSize(info.size)} · updated ${String(info.uploadedAt||"").slice(0,10)}`;
      const src=`/api/freelancers/${freelancerId}/resume?v=${encodeURIComponent(info.uploadedAt)}`;
      const open=el("a","small-button","Open full screen ↗");open.href=src;open.target="_blank";open.rel="noopener";
      const dl=el("a","small-button","Download");dl.href=`${src}&download=1`;
      actions.append(open,dl);
      const frame=el("iframe","resume-frame");frame.src=src;frame.title=`${info.fileName} (resume)`;frame.loading="lazy";
      body.append(actions,frame,el("p","board-hint","If the preview doesn't show on your device, use Open or Download."));
    }else{
      status.textContent=editable?"No resume yet":"";
      body.append(el("p","feed-count",editable?"Add your resume as a PDF so clients can read it on your profile.":"This freelancer hasn't added a resume yet."));
    }
    if(editable){
      const input=el("input");input.type="file";input.accept="application/pdf,.pdf";input.className="photo-file";input.id=`resume-file-${freelancerId}`;
      const pick=el("label","small-button",info.hasResume?"Replace PDF":"Upload PDF");pick.htmlFor=input.id;
      input.onchange=async()=>{
        const file=input.files[0];if(!file)return;
        if(file.type&&file.type!=="application/pdf"&&!/\.pdf$/i.test(file.name)){toast("Choose a PDF file");return}
        if(file.size>4*1024*1024){toast("The resume must be 4 MB or smaller");return}
        pick.textContent="Uploading…";
        try{
          const r=await fetch(`/api/freelancer/resume?name=${encodeURIComponent(file.name)}`,{method:"PUT",headers:{"Content-Type":"application/pdf"},body:file});
          if(!r.ok){const b=await r.json().catch(()=>({error:"Upload failed"}));throw new Error(b.error)}
          toast("Resume saved");render();
        }catch(e){toast(e.message);pick.textContent=info.hasResume?"Replace PDF":"Upload PDF"}
      };
      actions.prepend(input,pick);
      if(info.hasResume){
        const rm=el("button","small-button","Remove");rm.type="button";
        rm.onclick=async()=>{if(!await confirmAction("Remove your resume?","Clients will no longer see it on your profile.","Remove"))return;try{await api("/api/freelancer/resume",{method:"DELETE"});toast("Resume removed");render()}catch(e){toast(e.message)}};
        actions.append(rm);
      }
      if(!info.hasResume)body.prepend(actions);
    }
  }
  render();
  return s;
}

/* ---------- Client reputation (rated by freelancers) ---------- */
export function clientRatingText(r){
  return r&&r.reviewCount?`${stars(r.rating)} ${Number(r.rating).toFixed(1)} · ${r.reviewCount} review${r.reviewCount===1?"":"s"}`:"New client · no ratings yet";
}
export function clientReviewItem(r){
  const item=el("article","review-item");
  const head=el("div","review-head");
  head.append(el("span","review-stars",stars(r.rating)),el("span","review-meta",`Verified freelancer · ${r.gigTitle||"Gig"} · ${String(r.createdAt||"").slice(0,10)}`));
  item.append(head,el("p","review-text",r.comment||"No written feedback."));
  return item;
}
/** Side drawer with a client's rating and reviews from freelancers. onMessage(client) adds a Message button. */
export async function openClientProfile(clientId,{onMessage}={}){
  const backdrop=el("div","drawer-backdrop");
  const drawer=el("aside","profile-drawer");drawer.setAttribute("role","dialog");drawer.setAttribute("aria-modal","true");
  const close=el("button","drawer-close","×");close.type="button";close.setAttribute("aria-label","Close profile");
  drawer.append(close,el("p","feed-count","Loading client…"));
  backdrop.append(drawer);document.body.append(backdrop);
  requestAnimationFrame(()=>backdrop.classList.add("open"));
  const onKey=e=>{if(e.key==="Escape")dismiss()};
  function dismiss(){backdrop.classList.remove("open");document.removeEventListener("keydown",onKey);setTimeout(()=>backdrop.remove(),300)}
  document.addEventListener("keydown",onKey);
  close.onclick=dismiss;backdrop.onclick=e=>{if(e.target===backdrop)dismiss()};close.focus();
  let c;
  try{c=await api(`/api/clients/${clientId}/profile`)}catch(e){drawer.replaceChildren(close,el("p","feed-count",e.message));return}
  const header=el("header","drawer-header");
  const who=el("div","drawer-who");
  who.append(el("p","board-kicker","CLIENT"),el("h2","",c.fullName),el("p","drawer-rating",clientRatingText(c)));
  const meta=el("div","drawer-meta");meta.append(chip(`Member since ${String(c.memberSince||"").slice(0,7)}`));who.append(meta);
  header.append(avatar(c.clientId,c.fullName,"talent-avatar drawer-avatar"),who);
  const nodes=[close,header];
  if(onMessage){const m=el("button","feed-action","Message client");m.type="button";m.onclick=()=>{dismiss();onMessage(c)};nodes.push(m)}
  const rev=section("What freelancers say",clientRatingText(c));
  if(c.reviews.length)c.reviews.forEach(r=>rev.append(clientReviewItem(r)));
  else rev.append(el("p","feed-count","No freelancer has rated this client yet."));
  nodes.push(rev);
  drawer.replaceChildren(...nodes);
}

export function section(titleText,countText){
  const s=el("section","showcase-section");
  const h=el("div","showcase-head");h.append(el("h3","",titleText));if(countText!=null)h.append(el("span","feed-count",countText));
  s.append(h);return s;
}

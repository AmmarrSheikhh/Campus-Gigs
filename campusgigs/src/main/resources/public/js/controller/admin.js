import { api } from "../model/api.js";
import { guard, toast, el, openModal, confirmAction, mountNotifications, bigModal, money, statusLabel, filterBar, OUTCOME_LABEL,
  avatar, mountProfileChip } from "./dashboard.js";
import { renderMessages, mountChatBadge } from "./chat.js";

const content=document.querySelector("#view-content");const title=document.querySelector("#view-title");
let users=[],disputes=[],history=[],transactions=[],me=null;let chatTarget=null;let disputeTab="open";
const RAISED_BY={CLIENT:"client",FREELANCER:"freelancer",ADMIN:"admin"};
const ROLE_LABEL={CLIENT:"Client",FREELANCER:"Freelancer",ADMINISTRATOR:"Admin"};
const chatBadge=mountChatBadge(document.querySelector('[data-view="messages"]'));

async function loadAll(view){
  try{
    await guard("admin");
    [users,disputes,history,transactions,me]=await Promise.all([
      api("/api/admin/users").catch(()=>[]),api("/api/admin/disputes").catch(()=>[]),
      api("/api/admin/disputes/history").catch(()=>[]),api("/api/admin/transactions").catch(()=>[]),api("/api/me").catch(()=>null)]);
    mountProfileChip(me);
    show(view||document.querySelector(".dash-nav button.active")?.dataset.view||"overview");
  }catch(e){toast(e.message)}
}
function panel(){return el("section","panel")}
function stats(items){const g=el("div","stat-grid");items.forEach(i=>{const c=el("div","stat-card");c.append(el("span","",i.label),el("strong","",i.value));g.append(c)});return g}
function date(v){return v?new Date(v).toLocaleDateString(undefined,{day:"numeric",month:"short",year:"numeric"}):"—"}
function dateTime(v){return v?new Date(v).toLocaleString(undefined,{day:"numeric",month:"short",year:"numeric",hour:"2-digit",minute:"2-digit"}):"—"}
function messageUser(u){chatTarget={userId:u.userId,fullName:u.fullName,role:u.role};show("messages")}

/* ---------- OVERVIEW ---------- */
function renderOverview(){
  title.textContent="Overview.";content.replaceChildren();
  const held=transactions.filter(t=>t.status==="HELD"||t.status==="FROZEN").reduce((s,t)=>s+Number(t.amount||0),0);
  content.append(stats([{label:"TOTAL USERS",value:users.length},{label:"OPEN DISPUTES",value:disputes.length},{label:"TRANSACTIONS",value:transactions.length},{label:"IN ESCROW NOW",value:money(held)}]));
  const p=panel();p.append(el("div","panel-head","TOKEN INTEGRITY"));p.append(el("div","empty","All balances and escrow records are being verified."));
  content.append(p);
}

/* ---------- USERS ---------- */
/* Forgot-password requests: the user chose a new password; an admin confirms it's them and approves. */
function passwordRequestsPanel(){
  const p=panel();p.hidden=true;
  api("/api/admin/password-requests").then(list=>{
    if(!list.length)return;
    p.hidden=false;
    p.append(el("div","panel-head",`PASSWORD CHANGE REQUESTS (${list.length}) · APPROVE ONLY AFTER CONFIRMING IT'S REALLY THEM`));
    const table=el("table","admin-table");table.innerHTML="<thead><tr><th>User</th><th>How to confirm it's them</th><th>Requested</th><th></th></tr></thead>";
    const tbody=el("tbody");
    list.forEach(r=>{
      const tr=el("tr");
      const who=el("td");const w=el("div","admin-who");w.append(avatar(r.userId,r.fullName),document.createTextNode(r.fullName));who.append(w,el("small","",`${r.email} · ${ROLE_LABEL[r.role]||r.role}`));
      const td=el("td");const actions=el("div","row-actions");
      const self=me&&r.userId===me.userId;
      if(self)actions.append(el("small","","Another admin must approve this"));
      else{
        const ok=el("button","small-button","Approve");ok.onclick=()=>decidePasswordRequest(r,true);
        const msg=el("button","small-button","Message");msg.onclick=()=>messageUser({userId:r.userId,fullName:r.fullName,role:r.role});
        const no=el("button","small-button","Reject");no.onclick=()=>decidePasswordRequest(r,false);
        actions.append(ok,msg,no);
      }
      td.append(actions);
      tr.append(who,el("td","",r.note||"No note given"),el("td","",dateTime(r.createdAt)),td);tbody.append(tr);
    });
    table.append(tbody);p.append(table);
  }).catch(()=>{});
  return p;
}
async function decidePasswordRequest(r,approve){
  if(approve){
    if(!await confirmAction(`Change ${r.fullName}'s password?`,`Only approve if you've confirmed this request really came from ${r.fullName} (${r.email}), e.g. in person, by phone, or using their note: "${r.note||"none"}". Anyone can type someone else's email here. After approval they sign in with the password they chose, and any older password stops working.`,"It's them, approve"))return;
  }else if(!await confirmAction("Reject this request?",`${r.fullName}'s password stays the same, and they're notified.`,"Reject request"))return;
  try{await api(`/api/admin/password-requests/${r.requestId}/${approve?"approve":"reject"}`,{method:"POST",body:JSON.stringify({})});toast(approve?"Password changed. They can sign in now":"Request rejected");renderUsers()}
  catch(e){toast(e.message)}
}
function renderUsers(){
  title.textContent="Users.";content.replaceChildren();content.append(passwordRequestsPanel());const p=panel();p.append(el("div","panel-head","USER DIRECTORY"));
  const table=el("table","admin-table");table.innerHTML="<thead><tr><th>Name</th><th>Email</th><th>Role</th><th>Status</th><th>Balance</th><th></th></tr></thead>";
  const tbody=el("tbody");
  users.forEach(u=>{
    const self=me&&u.userId===me.userId;
    const who=el("td");const wrap=el("div","admin-who");wrap.append(avatar(u.userId,u.fullName),document.createTextNode(u.fullName+(self?" (you)":"")));who.append(wrap);
    const tr=el("tr");tr.append(who,el("td","",u.email),el("td","",ROLE_LABEL[u.role]||u.role),el("td","",u.status||u.accountStatus),el("td","",`${money(u.tokenBalance)} tokens`));
    const td=el("td");const actions=el("div","row-actions");
    if(!self){
      const msg=el("button","small-button","Message");msg.onclick=()=>messageUser(u);actions.append(msg);
      const status=u.status||u.accountStatus;const suspend=status!=="SUSPENDED";
      const b=el("button","small-button",suspend?"Suspend":"Reactivate");
      b.onclick=async()=>{if(await confirmAction(suspend?"Suspend account?":"Reactivate account?",`This changes access for ${u.fullName}.`,suspend?"Suspend":"Reactivate")){try{await api(`/api/admin/users/${u.userId}/status`,{method:"PATCH",body:JSON.stringify({status:suspend?"SUSPENDED":"ACTIVE"})});toast("Account status changed");await loadAll("users")}catch(e){toast(e.message)}}};
      const reset=el("button","small-button","Reset password");reset.onclick=()=>resetPassword(u);
      const del=el("button","small-button","Delete");del.onclick=()=>deleteUser(u);
      actions.append(b,reset,del);
    }
    td.append(actions);tr.append(td);tbody.append(tr);
  });
  table.append(tbody);p.append(table);content.append(p);
}
/* Admin-assisted password reset: creates a one-time link the admin sends to the user. */
async function resetPassword(u){
  if(!await confirmAction(`Create a reset link for ${u.fullName}?`,`You'll get a one-time link that lets ${u.fullName} choose a new password. Any earlier reset link for them stops working. Send it to ${u.email} yourself (it isn't emailed automatically).`,"Create link"))return;
  let r;
  try{r=await api(`/api/admin/users/${u.userId}/reset-link`,{method:"POST"})}catch(e){toast(e.message);return}
  const {modal,close,dismiss}=bigModal("contract-modal");
  const box=el("input");box.readOnly=true;box.value=r.url;box.className="contact-search";box.setAttribute("aria-label","Reset link");
  const copy=el("button","feed-action","Copy link");copy.type="button";
  copy.onclick=async()=>{try{await navigator.clipboard.writeText(r.url);copy.textContent="Copied ✓"}catch(e){box.select();toast("Press Ctrl+C to copy")}};
  const mail=el("a","small-button","Open an email to "+r.email);
  mail.href=`mailto:${encodeURIComponent(r.email)}?subject=${encodeURIComponent("Reset your Campus Gigs password")}&body=${encodeURIComponent(`Hi ${r.fullName},\n\nUse this link within ${r.minutes} minutes to choose a new Campus Gigs password:\n${r.url}\n\nIt works once.`)}`;
  mail.style.cssText="display:grid;place-items:center;text-decoration:none;margin-top:8px";
  const done=el("button","small-button","Done");done.type="button";done.style.marginTop="8px";done.onclick=dismiss;
  modal.replaceChildren(close,el("p","board-kicker","PASSWORD RESET LINK"),el("h2","",u.fullName),
    el("p","board-hint",`Works once, for ${r.minutes} minutes. Only send it to ${r.email}. Anyone with this link can set the password.`),box,copy,mail,done);
  box.focus();box.select();
}
async function deleteUser(u){
  if(!await confirmAction(`Delete ${u.fullName}'s account?`,
    `${u.fullName} won't be able to sign in again and their ${money(u.tokenBalance)} token balance is forfeited. Their profile, portfolio, messages and notifications are removed. If they have past gigs or payments, those records are kept under the name "Deleted user" so the other party's history stays correct. Users with active gigs can't be deleted until those gigs are removed or their disputes resolved. This can't be undone.`,
    "Delete account"))return;
  try{
    const r=await api(`/api/admin/users/${u.userId}`,{method:"DELETE"});
    toast(r.outcome==="DELETED"?"Account deleted":"Account deleted. Past gigs and payments now show \"Deleted user\"");
    await loadAll("users");
  }catch(e){toast(e.message)}
}

/* ---------- GIGS ---------- */
const GIG_SCOPES=[{value:"ACTIVE",label:"Active (open, in progress, submitted, disputed)"},{value:"OPEN",label:"Open"},{value:"IN_PROGRESS",label:"In progress"},{value:"SUBMITTED",label:"Submitted"},{value:"DISPUTED",label:"Disputed"},{value:"COMPLETED",label:"Completed"},{value:"CANCELLED",label:"Cancelled"},{value:"ALL",label:"All gigs"}];
const REMOVABLE=["OPEN","IN_PROGRESS","SUBMITTED"];
function renderGigs(){
  title.textContent="Gigs.";content.replaceChildren();
  const filters=filterBar([
    {name:"scope",type:"select",label:"Show",options:GIG_SCOPES},
    {name:"q",type:"search",label:"Search",placeholder:"Gig title, client or freelancer"}
  ],fetchGigs);
  const summary=el("div");const p=panel();
  content.append(filters.node,summary,p);
  async function fetchGigs(values){
    p.replaceChildren(el("div","panel-head","LOADING GIGS…"));
    let gigs;
    try{gigs=await api(`/api/admin/gigs?${new URLSearchParams(values)}`)}catch(e){p.replaceChildren(el("div","empty",e.message));return}
    const count=s=>gigs.filter(g=>g.status===s).length;
    summary.replaceChildren(stats([{label:"OPEN",value:count("OPEN")},{label:"IN PROGRESS",value:count("IN_PROGRESS")},{label:"SUBMITTED",value:count("SUBMITTED")},{label:"DISPUTED",value:count("DISPUTED")}]));
    p.replaceChildren(el("div","panel-head",`${gigs.length} GIG${gigs.length===1?"":"S"}${gigs.length>=300?" · SHOWING THE NEWEST 300, SEARCH TO NARROW":""}`));
    if(!gigs.length){p.append(el("div","empty","No gigs match these filters."));return}
    const table=el("table","admin-table");table.innerHTML="<thead><tr><th>Gig</th><th>Client → Freelancer</th><th>Reward</th><th>Deadline</th><th>Status</th><th></th></tr></thead>";
    const tbody=el("tbody");
    gigs.forEach(g=>{
      const tr=el("tr");
      const name=el("td");name.append(el("strong","",g.title),el("small","",`#${g.gigId} · posted ${date(g.createdAt)} · ${g.applicationCount} application${g.applicationCount===1?"":"s"}`));
      const who=el("td");who.append(document.createTextNode(g.clientName),el("small","",g.freelancerName?`→ ${g.freelancerName}`:"→ not hired yet"));
      const st=el("td");st.append(el("span","status "+g.status,statusLabel(g.status)));
      tr.append(name,who,el("td","",`${money(g.budget)} tokens`),el("td","",date(g.deadline)),st);
      const td=el("td");const actions=el("div","row-actions");
      if(REMOVABLE.includes(g.status)){const rm=el("button","small-button","Remove");rm.onclick=()=>removeGig(g,()=>fetchGigs(filters.values()));actions.append(rm)}
      if(g.status==="DISPUTED"){const go=el("button","small-button","Open dispute");go.onclick=()=>{disputeTab="open";show("disputes")};actions.append(go)}
      td.append(actions);tr.append(td);tbody.append(tr);
    });
    table.append(tbody);p.append(table);
  }
  fetchGigs(filters.values());
}
async function removeGig(g,after){
  const d=await openModal(`Remove "${g.title}"`,[{name:"reason",label:"Reason (sent to the client and freelancer)",tag:"textarea",placeholder:"e.g. Breaks the campus code of conduct"}],"Review removal");
  if(!d)return;
  const refund=`${money(g.budget)} tokens held in escrow go back to ${g.clientName}.`;
  const worker=g.freelancerName?` ${g.freelancerName} is working on it and will be told it was removed.`:"";
  if(!await confirmAction("Remove this gig?",`"${g.title}" will be cancelled. ${refund}${worker} Pending applications are declined.`,"Remove gig"))return;
  try{const r=await api(`/api/admin/gigs/${g.gigId}/remove`,{method:"POST",body:JSON.stringify({reason:d.reason})});toast(`Gig removed · ${money(r.refunded)} tokens refunded to the client`);await after()}catch(e){toast(e.message)}
}

/* ---------- TRANSACTIONS (escrow payments) ---------- */
const TX_LABEL={HELD:"Held in escrow",FROZEN:"Frozen (dispute)",RELEASED:"Released to freelancer",REFUNDED:"Refunded to client",SPLIT:"Split by admin"};
const MOVE_LABEL={LOCK:"Locked in escrow",RELEASE:"Paid to freelancer",REFUND:"Refunded to client",OVERRIDE:"Dispute payout"};
const TX_ACTIONS={
  RELEASED:{label:"Release to freelancer",help:t=>`Pays ${money(t.amount)} tokens to ${t.freelancerName||"the freelancer"} and marks the gig completed.`},
  REFUNDED:{label:"Refund client",help:t=>`Returns ${money(t.amount)} tokens to ${t.clientName} and cancels the gig.`},
  FROZEN:{label:"Freeze payment",help:()=>"Stops anyone being paid and opens an admin dispute, so you can then release, refund or split it from Disputes."},
  HELD:{label:"Unfreeze",help:()=>"Dismisses the open dispute, puts the payment back on hold and lets the work continue."}
};
function txBadge(status){return el("span",`tx-status ${status}`,TX_LABEL[status]||status)}
function renderTransactions(){
  title.textContent="Transactions.";content.replaceChildren();
  const filters=filterBar([
    {name:"status",type:"select",label:"Status",options:[{value:"ALL",label:"All transactions"},...Object.entries(TX_LABEL).map(([value,label])=>({value,label}))]},
    {name:"q",type:"search",label:"Search",placeholder:"Gig, client, freelancer or #id"}
  ],fetchList);
  const summary=el("div");const p=panel();content.append(filters.node,summary,p);
  async function fetchList(values){
    p.replaceChildren(el("div","panel-head","LOADING TRANSACTIONS…"));
    let list;
    try{list=await api(`/api/admin/transactions?${new URLSearchParams(values)}`)}catch(e){p.replaceChildren(el("div","empty",e.message));return}
    const total=s=>list.filter(t=>t.status===s).reduce((n,t)=>n+Number(t.amount||0),0);
    summary.replaceChildren(stats([{label:"HELD",value:money(total("HELD"))},{label:"FROZEN",value:money(total("FROZEN"))},{label:"RELEASED",value:money(total("RELEASED"))},{label:"REFUNDED",value:money(total("REFUNDED"))}]));
    p.replaceChildren(el("div","panel-head",`${list.length} TRANSACTION${list.length===1?"":"S"} · TOKENS · NEWEST ACTIVITY FIRST`));
    if(!list.length){p.append(el("div","empty","No transactions match these filters."));return}
    const table=el("table","admin-table");table.innerHTML="<thead><tr><th>Transaction</th><th>Client → Freelancer</th><th>Amount</th><th>Status</th><th>Last change</th><th></th></tr></thead>";
    const tbody=el("tbody");
    list.forEach(t=>{
      const tr=el("tr");
      const gig=el("td");gig.append(el("strong","",`#${t.transactionId} · ${t.gigTitle}`),el("small","",`Gig ${statusLabel(t.gigStatus).toLowerCase()}`));
      const who=el("td");who.append(document.createTextNode(t.clientName),el("small","",`→ ${t.freelancerName||"not hired yet"}`));
      const st=el("td");st.append(txBadge(t.status));
      const td=el("td");const actions=el("div","row-actions");
      const view=el("button","small-button",t.allowedStatuses.length?"Details / change":"Details");view.onclick=()=>openTransaction(t.transactionId,()=>fetchList(filters.values()));
      actions.append(view);td.append(actions);
      tr.append(gig,who,el("td","",`${money(t.amount)}`),st,el("td","",dateTime(t.updatedAt)),td);tbody.append(tr);
    });
    table.append(tbody);p.append(table);
  }
  fetchList(filters.values());
}
async function openTransaction(id,after){
  const {modal,close,dismiss}=bigModal("contract-modal dispute-modal");
  modal.append(el("p","feed-count","Loading transaction…"));
  let d;
  try{d=await api(`/api/admin/transactions/${id}`)}catch(e){modal.replaceChildren(close,el("p","feed-count",e.message));return}
  const t=d.transaction;
  const head=el("div","board-head");
  const h=el("div");h.append(el("p","board-kicker",`TRANSACTION #${t.transactionId} · GIG #${t.gigId}`),el("h2","",t.gigTitle));
  head.append(h,txBadge(t.status));
  const parties=el("div","contract-parties");
  [["Client (pays)",t.clientName,t.clientId,"CLIENT"],["Freelancer (gets paid)",t.freelancerName,t.freelancerId,"FREELANCER"]].forEach(([label,name,uid,role])=>{
    const p=el("div","contract-party");p.append(el("span","contract-label",label),el("strong","",name||"Not hired yet"));
    if(uid){const m=el("button","small-button","Message");m.type="button";m.style.marginTop="8px";m.onclick=()=>{dismiss();messageUser({userId:uid,fullName:name,role})};p.append(m)}
    parties.append(p);
  });
  const terms=el("dl","contract-terms");
  [["Amount",`${money(t.amount)} tokens`],["Payment status",TX_LABEL[t.status]||t.status],["Gig status",statusLabel(t.gigStatus)],
   ["Gig deadline",dateTime(d.deadline)],["Created",dateTime(t.createdAt)],["Last change",dateTime(t.updatedAt)]]
    .forEach(([k,v])=>terms.append(el("dt","",k),el("dd","",v)));
  const nodes=[close,head,parties,terms];
  if(d.gigDescription)nodes.push(el("p","drawer-bio",d.gigDescription));

  nodes.push(el("h3","tx-section-title","Token movements"));
  const moves=el("ul","tx-list");
  if(!d.movements.length)moves.append(Object.assign(el("li"),{textContent:"No ledger entries for this gig."}));
  d.movements.forEach(m=>{const li=el("li");li.append(el("span","",`${MOVE_LABEL[m.type]||m.type} · ${m.userName||"user #"+m.userId}`),el("strong","",`${money(m.amount)} tokens`),el("small","",`Ledger #${m.entryId} · ${dateTime(m.createdAt)}`));moves.append(li)});
  nodes.push(moves);

  nodes.push(el("h3","tx-section-title","Admin status changes"));
  const changes=el("ul","tx-list");
  if(!d.changes.length)changes.append(Object.assign(el("li"),{textContent:"No manual changes."}));
  d.changes.forEach(c=>{const li=el("li");li.append(el("span","",`${TX_LABEL[c.fromStatus]||c.fromStatus} → ${TX_LABEL[c.toStatus]||c.toStatus}`),el("strong","",c.adminName||"Admin"),el("small","",`${dateTime(c.createdAt)} · ${c.reason}`));changes.append(li)});
  nodes.push(changes);
  nodes.push(statusForm(t,dismiss,after));
  modal.replaceChildren(...nodes);
}
function statusForm(t,dismiss,after){
  const form=el("form","decision");form.append(el("h3","","Change status"));
  if(t.status==="FROZEN"){
    const go=el("button","small-button","Release, refund or split it in Disputes");go.type="button";
    go.onclick=()=>{dismiss();disputeTab="open";show("disputes")};
    form.append(el("p","board-hint","This payment is frozen by a dispute. To pay someone, decide the dispute. Or unfreeze it below to let the work continue."),go);
  }
  if(!t.allowedStatuses.length){
    form.append(el("p","board-hint",["RELEASED","REFUNDED","SPLIT"].includes(t.status)
      ?"This payment is settled: the tokens are already in someone's wallet, so its status can't be changed here. If it was wrong, message both people and agree a fix."
      :"There's no status change available for this transaction right now."));
    return form;
  }
  const options=el("div","segmented");options.setAttribute("role","radiogroup");options.setAttribute("aria-label","New status");
  t.allowedStatuses.forEach((s,i)=>{const l=el("label");const r=el("input");r.type="radio";r.name="status";r.value=s;r.checked=i===0;r.onchange=paint;l.append(r,document.createTextNode(TX_ACTIONS[s].label));options.append(l)});
  const help=el("p","board-hint");
  const reasonLabel=el("label","notes-label","Reason (saved in the audit log and sent to both people)");
  const reason=el("textarea");reason.maxLength=200;reason.required=true;reasonLabel.append(reason);
  const error=el("p","form-error");error.setAttribute("role","alert");
  const actions=el("div","modal-actions");const cancel=el("button","","Cancel");cancel.type="button";cancel.onclick=dismiss;
  const submit=el("button","","Apply change");submit.type="submit";actions.append(cancel,submit);
  form.append(options,help,reasonLabel,error,actions);
  const selected=()=>form.querySelector('input[name="status"]:checked')?.value;
  function paint(){help.textContent=TX_ACTIONS[selected()].help(t)}
  paint();
  form.onsubmit=async e=>{
    e.preventDefault();error.textContent="";
    const status=selected();
    if(!reason.value.trim()){error.textContent="Add a reason.";reason.focus();return}
    if(!await confirmAction(`${TX_ACTIONS[status].label}?`,`${TX_ACTIONS[status].help(t)} Both people are notified. This is logged under your name.`,"Apply change"))return;
    submit.disabled=true;
    try{await api(`/api/admin/transactions/${t.transactionId}/status`,{method:"POST",body:JSON.stringify({status,reason:reason.value.trim()})});toast("Transaction updated");dismiss();await loadAll("transactions")}
    catch(err){error.textContent=err.message;submit.disabled=false}
  };
  return form;
}

/* ---------- DISPUTES (open queue + resolved history) ---------- */
function renderDisputes(){
  title.textContent="Disputes.";content.replaceChildren();
  const tabs=el("div","tab-row");tabs.setAttribute("role","tablist");
  [["open",`Open queue (${disputes.length})`],["history",`Resolved history (${history.length})`]].forEach(([key,label])=>{
    const b=el("button",key===disputeTab?"active":"",label);b.type="button";b.setAttribute("role","tab");b.setAttribute("aria-selected",String(key===disputeTab));
    b.onclick=()=>{disputeTab=key;renderDisputes()};tabs.append(b);
  });
  content.append(tabs);
  const p=panel();
  if(disputeTab==="open"){
    p.append(el("div","panel-head","OPEN DISPUTE QUEUE · OLDEST FIRST"));
    if(!disputes.length)p.append(el("div","empty","No open disputes."));
    disputes.forEach(d=>{
      const row=el("div","gig-row clickable");row.tabIndex=0;
      const s=el("div","gig-summary");s.append(el("h3","",d.gigTitle),el("p","",`${d.clientName} (client) vs ${d.freelancerName||"—"} (freelancer) · raised by the ${RAISED_BY[d.raisedByRole]||"admin"} ${date(d.createdAt)}`));
      row.append(s,el("p","",`${money(d.amount)} TOKENS`),el("p","",d.reason.length>60?d.reason.slice(0,57)+"…":d.reason),el("span","status DISPUTED","OPEN"));
      const actions=el("div","row-actions");const review=el("button","","REVIEW + RESOLVE");review.onclick=()=>openDisputeReview(d.disputeId);actions.append(review);row.append(actions);
      row.onclick=e=>{if(!e.target.closest("button"))openDisputeReview(d.disputeId)};
      row.onkeydown=e=>{if((e.key==="Enter"||e.key===" ")&&e.target===row){e.preventDefault();openDisputeReview(d.disputeId)}};
      p.append(row);
    });
  }else{
    p.append(el("div","panel-head","RESOLVED DISPUTES · NEWEST FIRST"));
    if(!history.length)p.append(el("div","empty","No disputes have been resolved yet."));
    else{
      const table=el("table","admin-table");table.innerHTML="<thead><tr><th>Gig</th><th>Client → Freelancer</th><th>Outcome</th><th>Resolved</th><th></th></tr></thead>";
      const tbody=el("tbody");
      history.forEach(d=>{
        const tr=el("tr");
        const gig=el("td");gig.append(el("strong","",d.gigTitle),el("small","",`#${d.disputeId} · ${money(d.amount)} tokens · raised by ${RAISED_BY[d.raisedByRole]||"admin"}`));
        const who=el("td");who.append(document.createTextNode(d.clientName),el("small","",`→ ${d.freelancerName||"—"}`));
        const out=el("td");
        if(d.resolutionType){out.append(el("span",`outcome-badge ${d.resolutionType}`,OUTCOME_LABEL[d.resolutionType]),el("small","",`Freelancer ${money(d.freelancerAmount)} · Client ${money(d.clientAmount)}`))}
        else out.append(el("small","","Outcome not recorded (resolved before history tracking)"));
        const when=el("td");when.append(document.createTextNode(date(d.resolvedAt)),el("small","",d.resolvedByName?`by ${d.resolvedByName}`:""));
        const td=el("td");const view=el("button","small-button","Details");view.onclick=()=>openDisputeReview(d.disputeId);td.append(view);
        tr.append(gig,who,out,when,td);tbody.append(tr);
      });
      table.append(tbody);p.append(table);
    }
  }
  content.append(p);
}

/** Splits like the server: freelancer share rounded half-up to cents, client gets the rest. */
function splitAmounts(total,percent){
  const cents=Math.round(Number(total)*100);
  const freelancer=Math.round(cents*Number(percent)/100);
  return {freelancer:freelancer/100,client:(cents-freelancer)/100};
}
const RESOLUTION_LABEL={RELEASE:"Release to freelancer",REFUND:"Refund client",SPLIT:"Split payment"};

async function openDisputeReview(disputeId){
  const {modal,close,dismiss}=bigModal("contract-modal dispute-modal");
  modal.append(el("p","feed-count","Loading dispute…"));
  let d;
  try{d=await api(`/api/admin/disputes/${disputeId}`)}catch(e){modal.replaceChildren(close,el("p","feed-count",e.message));return}
  const open=d.status==="OPEN";

  const head=el("div","board-head");
  const t=el("div");t.append(el("p","board-kicker",`DISPUTE #${d.disputeId} · OPENED ${dateTime(d.createdAt).toUpperCase()}`),el("h2","",d.gigTitle));
  head.append(t,el("span","status "+(open?"DISPUTED":"COMPLETED"),open?"OPEN":"RESOLVED"));

  const parties=el("div","contract-parties");
  [["Client",d.clientName,d.clientEmail,d.clientId,"CLIENT"],["Freelancer",d.freelancerName,d.freelancerEmail,d.freelancerId,"FREELANCER"]].forEach(([label,name,mail,id,role])=>{
    const p=el("div","contract-party");p.append(el("span","contract-label",label),el("strong","",name||"—"));
    if(mail){const a=el("a","contract-mail",mail);a.href=`mailto:${mail}`;p.append(a)}
    if(d.raisedByRole===role)p.append(el("span","raised-tag","Raised this dispute"));
    if(id){const m=el("button","small-button",`Message ${label.toLowerCase()}`);m.type="button";m.style.marginTop="8px";m.onclick=()=>{dismiss();messageUser({userId:id,fullName:name,role})};p.append(m)}
    parties.append(p);
  });

  const reason=el("blockquote","dispute-quote");reason.append(el("small","",`Reason given by ${d.raisedByName} (${RAISED_BY[d.raisedByRole]||"admin"})`),document.createTextNode(d.reason));

  const progress=d.workSubmitted?"Work was submitted before the dispute":"Work was still in progress (nothing submitted)";
  const tasks=d.tasksTotal?`${d.tasksDone} of ${d.tasksTotal} tasks done`:"No tasks on the board";
  const terms=el("dl","contract-terms");
  [["Amount in escrow",`${money(d.amount)} tokens`],["Project status",`${statusLabel(d.gigStatus)} · ${progress}`],["Task board",tasks],
   ["Deadline",dateTime(d.deadline)+(d.deadline&&new Date(d.deadline)<new Date(d.createdAt)?" (passed before the dispute)":"")],["Gig posted",date(d.gigCreatedAt)],["Dispute opened",dateTime(d.createdAt)]]
    .forEach(([k,v])=>terms.append(el("dt","",k),el("dd","",v)));
  if(d.submissionNotes)terms.append(el("dt","","Submission notes"),el("dd","",d.submissionNotes));

  const nodes=[close,head,parties,reason,terms];
  if(d.gigDescription){const s=el("p","drawer-bio",d.gigDescription);nodes.splice(4,0,s)}
  nodes.push(open?decisionForm(d,dismiss):outcomeSummary(d));
  modal.replaceChildren(...nodes);
}

function outcomeSummary(d){
  const box=el("section","decision");
  box.append(el("h3","","Outcome"));
  if(!d.resolutionType){box.append(el("p","board-hint","This dispute was resolved before outcomes were recorded."))}
  else{
    box.append(el("span",`outcome-badge ${d.resolutionType}`,OUTCOME_LABEL[d.resolutionType]));
    const grid=el("div","outcome-grid");
    [[`Freelancer · ${d.freelancerName||"—"}`,d.freelancerAmount],[`Client · ${d.clientName}`,d.clientAmount]].forEach(([l,v])=>{const c=el("div","outcome-cell");c.append(el("span","",l),el("strong","",`${money(v)} tokens`));grid.append(c)});
    box.append(grid);
  }
  const terms=el("dl","contract-terms");
  [["Resolved",dateTime(d.resolvedAt)],["Resolved by",d.resolvedByName||"—"],["Admin notes",d.resolutionNotes||"—"]].forEach(([k,v])=>terms.append(el("dt","",k),el("dd","",v)));
  box.append(terms);
  return box;
}

function decisionForm(d,dismiss){
  const form=el("form","decision");
  form.append(el("h3","","Decision"));
  const blocked=d.raisedByRole==="CLIENT"?"The client raised this dispute, so a full release to the freelancer isn't an option."
    :d.raisedByRole==="FREELANCER"?"The freelancer raised this dispute, so a full refund to the client isn't an option.":"";
  if(blocked)form.append(el("p","board-hint",blocked));
  const options=el("div","segmented");options.setAttribute("role","radiogroup");options.setAttribute("aria-label","Resolution");
  d.allowedResolutions.forEach((type,i)=>{
    const l=el("label");const r=el("input");r.type="radio";r.name="type";r.value=type;r.checked=i===0;r.onchange=paint;
    l.append(r,document.createTextNode(RESOLUTION_LABEL[type]));options.append(l);
  });
  form.append(options);

  // Split slider: only shown when "Split payment" is selected.
  const split=el("div","split-control");
  const range=el("input");range.type="range";range.min="0";range.max="100";range.step="1";range.value="50";range.setAttribute("aria-label","Freelancer share (percent)");
  const num=el("input");num.type="number";num.min="0";num.max="100";num.step="1";num.value="50";num.setAttribute("aria-label","Freelancer share (percent)");
  range.oninput=()=>{num.value=range.value;paint()};
  num.oninput=()=>{const v=Math.max(0,Math.min(100,Number(num.value)||0));range.value=String(v);paint()};
  const splitLabel=el("p","board-hint","Freelancer's share of the escrow (%)");
  const splitWrap=el("div");splitWrap.append(splitLabel,split);split.append(range,num);
  form.append(splitWrap);

  const grid=el("div","outcome-grid");form.append(grid);

  const notesLabel=el("label","notes-label","Resolution notes (both parties will see this)");
  const notes=el("textarea");notes.required=true;notes.maxLength=2000;notes.placeholder="Explain the decision, e.g. what you checked and why";
  notesLabel.append(notes);form.append(notesLabel);
  const error=el("p","form-error");error.setAttribute("role","alert");form.append(error);

  const actions=el("div","modal-actions");const cancel=el("button","","Cancel");cancel.type="button";cancel.onclick=dismiss;
  const submit=el("button","","Resolve dispute");submit.type="submit";actions.append(cancel,submit);form.append(actions);

  function selected(){return form.querySelector('input[name="type"]:checked')?.value}
  function amounts(){
    const type=selected();const total=Number(d.amount);
    if(type==="RELEASE")return {freelancer:total,client:0};
    if(type==="REFUND")return {freelancer:0,client:total};
    return splitAmounts(total,range.value);
  }
  function paint(){
    splitWrap.hidden=selected()!=="SPLIT";
    const a=amounts();grid.replaceChildren();
    [[`Freelancer · ${d.freelancerName||"—"} receives`,a.freelancer],[`Client · ${d.clientName} receives`,a.client]].forEach(([l,v])=>{const c=el("div","outcome-cell");c.append(el("span","",l),el("strong","",`${money(v)} tokens`));grid.append(c)});
  }
  paint();

  form.onsubmit=async e=>{
    e.preventDefault();error.textContent="";
    const type=selected();if(!type){error.textContent="Choose a resolution.";return}
    if(!notes.value.trim()){error.textContent="Add resolution notes so both sides understand the decision.";notes.focus();return}
    const a=amounts();
    if(!await confirmAction(`${RESOLUTION_LABEL[type]}?`,`${d.freelancerName||"The freelancer"} receives ${money(a.freelancer)} tokens and ${d.clientName} receives ${money(a.client)} tokens for "${d.gigTitle}". Both are notified. This can't be undone.`,"Resolve dispute"))return;
    submit.disabled=true;
    try{
      await api(`/api/admin/disputes/${d.disputeId}/resolve`,{method:"POST",body:JSON.stringify({type,freelancerPercent:type==="SPLIT"?Number(range.value):0,notes:notes.value.trim()})});
      toast("Dispute resolved");dismiss();disputeTab="history";await loadAll("disputes");
    }catch(err){error.textContent=err.message;submit.disabled=false}
  };
  return form;
}

/* ---------- TOKENS: everyone's wallets + purchase requests ---------- */
let tokenTab="requests";
const REQ_LABEL={PENDING:"Waiting",APPROVED:"Approved",REJECTED:"Rejected"};
async function renderTokens(){
  title.textContent="Tokens.";content.replaceChildren();
  let pending=[];
  try{pending=await api("/api/admin/token-requests?status=PENDING")}catch(e){/* shown below */}
  const tabs=el("div","tab-row");tabs.setAttribute("role","tablist");
  [["requests",`Purchase requests${pending.length?` (${pending.length} waiting)`:""}`],["wallets","All wallets"]].forEach(([key,label])=>{
    const b=el("button",key===tokenTab?"active":"",label);b.type="button";b.setAttribute("role","tab");b.setAttribute("aria-selected",String(key===tokenTab));
    b.onclick=()=>{tokenTab=key;renderTokens()};tabs.append(b);
  });
  content.append(tabs);
  if(tokenTab==="requests")renderTokenRequests(pending);else renderWallets();
}
function renderTokenRequests(pending){
  const p=panel();p.append(el("div","panel-head","WAITING FOR PAYMENT CHECK · APPROVE ONLY AFTER THE MONEY HAS ARRIVED"));
  if(!pending.length)p.append(el("div","empty","No token purchase requests are waiting."));
  else{
    const table=el("table","admin-table");table.innerHTML="<thead><tr><th>Client</th><th>Tokens</th><th>Payment</th><th>Sent</th><th></th></tr></thead>";
    const tbody=el("tbody");
    pending.forEach(r=>{
      const tr=el("tr");
      const who=el("td");const w=el("div","admin-who");w.append(avatar(r.userId,r.userName),document.createTextNode(r.userName));who.append(w,el("small","",r.userEmail));
      const pay=el("td");pay.append(document.createTextNode(r.paymentMethod),el("small","",`Ref ${r.paymentReference}${r.note?` · "${r.note}"`:""}`));
      const td=el("td");const actions=el("div","row-actions");
      const ok=el("button","small-button","Approve");ok.onclick=()=>decideRequest(r,true);
      const no=el("button","small-button","Reject");no.onclick=()=>decideRequest(r,false);
      actions.append(ok,no);td.append(actions);
      tr.append(who,el("td","",`${money(r.amount)}`),pay,el("td","",dateTime(r.createdAt)),td);tbody.append(tr);
    });
    table.append(tbody);p.append(table);
  }
  content.append(p);
  const hist=panel();hist.append(el("div","panel-head","RECENT DECISIONS"));content.append(hist);
  api("/api/admin/token-requests?status=ALL").then(all=>{
    const done=all.filter(r=>r.status!=="PENDING").slice(0,30);
    if(!done.length){hist.append(el("div","empty","No decisions yet."));return}
    const ul=el("ul","tx-list");ul.style.margin="14px";
    done.forEach(r=>{const li=el("li");li.append(el("span","",`${r.userName} · ${money(r.amount)} tokens · ${r.paymentMethod}`),el("span",`request-status ${r.status}`,REQ_LABEL[r.status]),el("small","",`${dateTime(r.decidedAt)} by ${r.adminName||"admin"} · ref ${r.paymentReference}${r.adminNote?` · ${r.adminNote}`:""}`));ul.append(li)});
    hist.append(ul);
  }).catch(e=>hist.append(el("div","empty",e.message)));
}
async function decideRequest(r,approve){
  let note="";
  if(approve){
    if(!await confirmAction(`Approve ${money(r.amount)} tokens for ${r.userName}?`,`Only approve after you've confirmed the ${r.paymentMethod} payment with reference "${r.paymentReference}" has arrived. ${money(r.amount)} tokens are added to their wallet immediately and they're notified.`,"Payment received, approve"))return;
  }else{
    const d=await openModal(`Reject ${r.userName}'s request`,[{name:"note",label:"Reason (shown to the client)",tag:"textarea",placeholder:"e.g. No payment found with that reference"}],"Review");
    if(!d)return;note=d.note;
    if(!await confirmAction("Reject this request?",`${r.userName} gets no tokens and sees: "${note}".`,"Reject request"))return;
  }
  try{await api(`/api/admin/token-requests/${r.requestId}/${approve?"approve":"reject"}`,{method:"POST",body:JSON.stringify({note})});toast(approve?"Tokens added to the wallet":"Request rejected");renderTokens()}
  catch(e){toast(e.message)}
}
function renderWallets(){
  const filters=filterBar([
    {name:"role",type:"select",label:"Role",options:[{value:"ALL",label:"Everyone"},{value:"CLIENT",label:"Clients"},{value:"FREELANCER",label:"Freelancers"},{value:"ADMINISTRATOR",label:"Admins"}]},
    {name:"q",type:"search",label:"Search",placeholder:"Name or email"}
  ],fetchWallets);
  const summary=el("div");const p=panel();content.append(filters.node,summary,p);
  async function fetchWallets(values){
    p.replaceChildren(el("div","panel-head","LOADING WALLETS…"));
    let list;
    try{list=await api(`/api/admin/wallets?${new URLSearchParams(values)}`)}catch(e){p.replaceChildren(el("div","empty",e.message));return}
    const sum=k=>list.reduce((n,w)=>n+Number(w[k]||0),0);
    summary.replaceChildren(stats([{label:"WALLET BALANCES",value:money(sum("balance"))},{label:"LOCKED IN ESCROW",value:money(sum("inEscrow"))},{label:"BOUGHT",value:money(sum("purchased"))},{label:"USERS",value:list.length}]));
    p.replaceChildren(el("div","panel-head","EVERYONE'S TOKENS · BALANCE = SPENDABLE, ESCROW = LOCKED IN THEIR GIGS"));
    if(!list.length){p.append(el("div","empty","No users match."));return}
    const table=el("table","admin-table");table.innerHTML="<thead><tr><th>User</th><th>Role</th><th>Balance</th><th>In escrow</th><th>Bought</th><th></th></tr></thead>";
    const tbody=el("tbody");
    list.forEach(w=>{
      const tr=el("tr");
      const who=el("td");const box=el("div","admin-who");box.append(avatar(w.userId,w.fullName),document.createTextNode(w.fullName));who.append(box,el("small","",w.email+(w.status!=="ACTIVE"?` · ${w.status.toLowerCase()}`:"")+(w.pendingRequests?` · ${w.pendingRequests} request waiting`:"")));
      const td=el("td");const actions=el("div","row-actions");
      const adj=el("button","small-button","Add / remove");adj.onclick=()=>adjustWallet(w,()=>fetchWallets(filters.values()));
      const hist=el("button","small-button","History");hist.onclick=()=>walletHistory(w.userId);
      actions.append(adj,hist);td.append(actions);
      tr.append(who,el("td","",ROLE_LABEL[w.role]||w.role),el("td","",money(w.balance)),el("td","",money(w.inEscrow)),el("td","",money(w.purchased)),td);
      tbody.append(tr);
    });
    table.append(tbody);p.append(table);
  }
  fetchWallets(filters.values());
}
async function adjustWallet(w,after){
  const d=await openModal(`Change ${w.fullName}'s tokens`,[
    {name:"direction",label:"Action",tag:"select",options:[{value:"add",label:"Add tokens"},{value:"remove",label:"Remove tokens"}]},
    {name:"amount",label:`How many tokens? (balance now ${money(w.balance)})`,type:"number",placeholder:"e.g. 200"},
    {name:"reason",label:"Reason (saved in the history and shown to the user)",tag:"textarea"}
  ],"Review change");
  if(!d)return;
  const n=Number(d.amount);
  if(!Number.isInteger(n)||n<1){toast("Enter a whole number of tokens above zero");return}
  const delta=d.direction==="remove"?-n:n;
  const after2=Number(w.balance)+delta;
  if(after2<0){toast(`${w.fullName} only has ${money(w.balance)} tokens`);return}
  if(!await confirmAction(`${delta>0?"Add":"Remove"} ${money(n)} tokens?`,`${w.fullName}'s balance goes from ${money(w.balance)} to ${money(after2)} tokens. They're notified with your reason.`,"Apply change"))return;
  try{const r=await api(`/api/admin/wallets/${w.userId}/adjust`,{method:"POST",body:JSON.stringify({amount:delta,reason:d.reason})});toast(`New balance: ${money(r.balance)} tokens`);await after()}
  catch(e){toast(e.message)}
}
async function walletHistory(userId){
  const {modal,close}=bigModal("contract-modal dispute-modal");
  modal.append(el("p","feed-count","Loading wallet…"));
  let d;
  try{d=await api(`/api/admin/wallets/${userId}`)}catch(e){modal.replaceChildren(close,el("p","feed-count",e.message));return}
  const w=d.wallet;
  const head=el("div","board-head");const h=el("div");h.append(el("p","board-kicker",`WALLET · ${ROLE_LABEL[w.role]||w.role}`),el("h2","",w.fullName));head.append(h);
  const terms=el("dl","contract-terms");
  [["Balance",`${money(w.balance)} tokens`],["Locked in escrow",`${money(w.inEscrow)} tokens`],["Bought",`${money(w.purchased)} tokens`],["Email",w.email]].forEach(([k,v])=>terms.append(el("dt","",k),el("dd","",v)));
  const adj=el("ul","tx-list");
  if(!d.adjustments.length)adj.append(Object.assign(el("li"),{textContent:"No admin changes."}));
  d.adjustments.forEach(a=>{const li=el("li");li.append(el("span","",a.reason),el("strong",Number(a.amount)>0?"amount-plus":"amount-minus",`${Number(a.amount)>0?"+":""}${money(a.amount)}`),el("small","",`${dateTime(a.createdAt)} · by ${a.adminName||"admin"} · balance after ${money(a.balanceAfter)}`));adj.append(li)});
  const req=el("ul","tx-list");
  if(!d.requests.length)req.append(Object.assign(el("li"),{textContent:"No purchase requests."}));
  d.requests.forEach(r=>{const li=el("li");li.append(el("span","",`${money(r.amount)} tokens · ${r.paymentMethod} · ref ${r.paymentReference}`),el("span",`request-status ${r.status}`,REQ_LABEL[r.status]),el("small","",`sent ${dateTime(r.createdAt)}${r.decidedAt?` · decided ${dateTime(r.decidedAt)} by ${r.adminName||"admin"}`:""}${r.adminNote?` · ${r.adminNote}`:""}`));req.append(li)});
  modal.replaceChildren(close,head,terms,el("h3","tx-section-title","Balance changes by admins"),adj,el("h3","tx-section-title","Token purchase requests"),req);
}

/* ---------- MESSAGES ---------- */
function renderMessagesView(){
  title.textContent="Messages.";content.replaceChildren();
  const startWith=chatTarget;chatTarget=null;
  renderMessages(content,{startWith,onRead:()=>chatBadge.refresh()});
}

/* ---------- SNAPSHOTS ---------- */
function renderSnapshots(){
  title.textContent="Snapshots.";content.replaceChildren();
  const help=el("div","snapshot-help");
  help.append(el("strong","","What is a snapshot?"),
    document.createTextNode(" A point-in-time copy of the platform's money and dispute activity, saved as one file you keep outside the app. Use it as an audit record, e.g. before a semester ends or before changing a lot of transactions."));
  const ul=el("ul");
  ["It contains every ledger entry (each lock, release, refund and dispute payout) and every dispute open at that moment.",
   "Opening a snapshot only reads it so you can review it. It never changes live balances, gigs or disputes.",
   "Files use Java serialization (.ser). Only open files you exported yourself."].forEach(t=>ul.append(el("li","",t)));
  help.append(ul);
  const p=panel();p.append(el("div","panel-head","ACTIVITY SNAPSHOT"));
  const grid=el("div","profile-grid");
  const exportCard=el("div","profile-card");const exp=el("button","primary","Download snapshot");
  exp.onclick=async()=>{const r=await fetch("/api/admin/snapshot/export",{method:"POST"});if(!r.ok){toast("Export failed");return}const blob=await r.blob();const a=document.createElement("a");a.href=URL.createObjectURL(blob);a.download=`activity-snapshot-${new Date().toISOString().slice(0,10)}.ser`;a.click();URL.revokeObjectURL(a.href);toast("Snapshot downloaded")};
  exportCard.append(el("h3","","Save a snapshot"),el("p","","Download today's ledger and open disputes as a file."),exp);
  const open=el("div","profile-card");open.append(el("h3","","Open a snapshot"),el("p","","Check a saved file and see what it contains."));
  const input=el("input");input.type="file";input.accept=".ser";input.setAttribute("aria-label","Snapshot file");
  const btn=el("button","small-button","Open file");btn.style.marginTop="10px";
  const result=el("div");
  btn.onclick=async()=>{
    if(!input.files[0]){toast("Choose a .ser file");return}
    const r=await fetch("/api/admin/snapshot/restore",{method:"POST",body:input.files[0]});
    const body=await r.json().catch(()=>({error:"That file couldn't be read"}));
    if(!r.ok){result.replaceChildren(el("p","form-error",body.error));return}
    showSnapshot(body,result);
  };
  open.append(input,btn);grid.append(exportCard,open);p.append(grid);
  content.append(help,p,result);
}
function showSnapshot(s,target){
  const p=panel();
  const total=s.transactions.reduce((n,t)=>n+Number(t.amount||0),0);
  p.append(el("div","panel-head",`SNAPSHOT ${s.snapshotId} · TAKEN ${dateTime(s.createdAt).toUpperCase()}`));
  const body=el("div");body.style.padding="16px";
  body.append(stats([{label:"LEDGER ENTRIES",value:s.transactions.length},{label:"OPEN DISPUTES",value:s.disputes.length},{label:"TOKENS MOVED",value:money(total)},{label:"FILE",value:"VALID ✓"}]));
  if(s.disputes.length){
    body.append(el("h3","tx-section-title","Disputes open at that time"));
    const ul=el("ul","tx-list");s.disputes.forEach(d=>{const li=el("li");li.append(el("span","",`Dispute #${d.disputeId} · gig #${d.gigId}`),el("strong","",d.status),el("small","",d.reason));ul.append(li)});body.append(ul);
  }
  body.append(el("h3","tx-section-title","Ledger entries (newest 100)"));
  const ul=el("ul","tx-list");
  [...s.transactions].reverse().slice(0,100).forEach(t=>{const li=el("li");li.append(el("span","",`${MOVE_LABEL[t.type]||t.type} · gig #${t.gigId} · user #${t.userId}`),el("strong","",`${money(t.amount)} tokens`),el("small","",`Ledger #${t.ledgerId} · ${dateTime(t.createdAt)}`));ul.append(li)});
  if(!s.transactions.length)ul.append(Object.assign(el("li"),{textContent:"No ledger entries in this snapshot."}));
  body.append(ul);p.append(body);target.replaceChildren(p);
}

const views={overview:renderOverview,users:renderUsers,gigs:renderGigs,transactions:renderTransactions,tokens:renderTokens,disputes:renderDisputes,messages:renderMessagesView,snapshots:renderSnapshots};
function show(view){
  const key=views[view]?view:"overview";
  document.querySelectorAll("[data-view]").forEach(x=>x.classList.toggle("active",x.dataset.view===key));
  views[key]();
}
document.querySelectorAll("[data-view]").forEach(b=>b.onclick=()=>show(b.dataset.view));
document.querySelector("#refresh").onclick=()=>loadAll();
document.querySelector("#logout").onclick=async()=>{await api("/api/logout",{method:"POST"});location.assign("/")};
mountNotifications(async n=>{
  if(String(n.type).startsWith("DISPUTE")){disputeTab="open";await loadAll("disputes")}
  else if(n.type==="PASSWORD_HELP"||n.type==="PASSWORD_REQUEST")await loadAll("users");
  else if(n.type==="TOKEN_REQUEST"){tokenTab="requests";await loadAll("tokens")}
});
loadAll("overview");

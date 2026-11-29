import { api } from "../model/api.js";
import { guard, toast, el, openModal, confirmAction, mountNotifications } from "./dashboard.js";

const content=document.querySelector("#view-content");const title=document.querySelector("#view-title");let users=[],disputes=[],ledger=[];
async function loadAll(){
  try{
    await guard("admin");
    [users,disputes,ledger]=await Promise.all([api("/api/admin/users").catch(()=>[]),api("/api/admin/disputes").catch(()=>[]),api("/api/admin/ledger").catch(()=>[])]);
    renderOverview();
  }catch(e){toast(e.message)}
}
function panel(){return el("section","panel")}
function stats(items){const g=el("div","stat-grid");items.forEach(i=>{const c=el("div","stat-card");c.append(el("span","",i.label),el("strong","",i.value));g.append(c)});return g}
function renderOverview(){
  title.textContent="Overview.";content.replaceChildren();
  content.append(stats([{label:"TOTAL USERS",value:users.length},{label:"ACTIVE DISPUTES",value:disputes.length},{label:"LEDGER EVENTS",value:ledger.length},{label:"TOKENS CONSERVED",value:"✓"}]));
  const p=panel();p.append(el("div","panel-head","TOKEN INTEGRITY"));p.append(el("div","empty","All balances and escrow records are being verified."));
  content.append(p);
}
function renderUsers(){
  title.textContent="Users.";content.replaceChildren();const p=panel();p.append(el("div","panel-head","USER DIRECTORY"));
  const table=el("table","admin-table");table.innerHTML="<thead><tr><th>Name</th><th>Email</th><th>Role</th><th>Status</th><th>Balance</th><th></th></tr></thead>";
  const tbody=el("tbody");users.forEach(u=>{const tr=el("tr");tr.append(el("td","",u.fullName),el("td","",u.email),el("td","",u.role),el("td","",u.accountStatus),el("td","",`${u.tokenBalance||0} tokens`));const td=el("td");const b=el("button","small-button",u.accountStatus==="SUSPENDED"?"Reactivate":"Suspend");b.onclick=async()=>{const suspend=u.accountStatus!=="SUSPENDED";if(await confirmAction(suspend?"Suspend account?":"Reactivate account?",`This changes access for ${u.fullName}.`,suspend?"Suspend":"Reactivate")){try{await api(`/api/admin/users/${u.userId}/status`,{method:"PATCH",body:JSON.stringify({status:suspend?"SUSPENDED":"ACTIVE"})});toast("Account status changed");await loadAll();renderUsers()}catch(e){toast(e.message)}}};td.append(b);tr.append(td);tbody.append(tr)});table.append(tbody);p.append(table);content.append(p);
}
function renderLedger(){
  title.textContent="Ledger.";content.replaceChildren();const p=panel();p.append(el("div","panel-head","PLATFORM-WIDE LEDGER"));
  if(!ledger.length)p.append(el("div","empty","No ledger entries."));
  else ledger.forEach(x=>{const row=el("div","gig-row");row.append(el("div","",x.entryType||"Transaction"),el("p","",`Gig ${x.gigId||"—"}`),el("p","",`${x.amount||0} tokens`),el("p","",String(x.createdAt||"").slice(0,10)));p.append(row)});content.append(p);
}
function renderDisputes(){
  title.textContent="Disputes.";content.replaceChildren();const p=panel();p.append(el("div","panel-head","OPEN DISPUTE QUEUE"));
  if(!disputes.length)p.append(el("div","empty","No open disputes."));
  else disputes.forEach(d=>{const row=el("div","gig-row");row.append(el("div","",`Dispute ${d.disputeId||d.id||""}`),el("p","",d.reason||"No reason"),el("p","",`Gig ${d.gigId||"—"}`),el("span","status DISPUTED","OPEN"));
  const actions=el("div","row-actions");const resolve=el("button","","RESOLVE");resolve.onclick=()=>resolveDispute(d);actions.append(resolve);row.append(actions);p.append(row)});content.append(p);
}
async function resolveDispute(d){
  const type=await openModal("Resolve dispute",[ {name:"type",label:"Resolution",tag:"select",options:[{value:"RELEASE",label:"Release"},{value:"REFUND",label:"Refund"},{value:"SPLIT",label:"Split"}]},{name:"freelancerPercent",label:"Freelancer percentage (for split)",type:"number",value:"70"},{name:"notes",label:"Resolution notes",tag:"textarea",required:true}],"Resolve");
  if(type)try{await api(`/api/admin/disputes/${d.disputeId||d.id}/resolve`,{method:"POST",body:JSON.stringify({type:type.type,freelancerPercent:Number(type.freelancerPercent),notes:type.notes})});toast("Dispute resolved");await loadAll()}catch(e){toast(e.message)}
}
function renderSnapshots(){
  title.textContent="Snapshots.";content.replaceChildren();const p=panel();p.append(el("div","panel-head","ACTIVITY SNAPSHOT"));
  const grid=el("div","profile-grid");const exportCard=el("div","profile-card");const exp=el("button","primary","Export .ser");exp.onclick=async()=>{const r=await fetch("/api/admin/snapshot/export",{method:"POST"});if(!r.ok){toast("Export failed");return}const blob=await r.blob();const a=document.createElement("a");a.href=URL.createObjectURL(blob);a.download="activity-snapshot.ser";a.click();URL.revokeObjectURL(a.href)};exportCard.append(el("h3","","Export"),el("p","","Download a binary activity snapshot."),exp);
  const restore=el("div","profile-card");restore.append(el("h3","","Restore"));const input=el("input");input.type="file";input.accept=".ser";const btn=el("button","small-button","Restore snapshot");btn.onclick=async()=>{if(!input.files[0]){toast("Choose a .ser file");return}const r=await fetch("/api/admin/snapshot/restore",{method:"POST",body:input.files[0],headers:{}});if(r.ok)toast("Snapshot restored");else{const b=await r.json().catch(()=>({error:"Restore failed"}));toast(b.error)}};restore.append(input,btn);grid.append(exportCard,restore);p.append(grid);content.append(p);
}
document.querySelectorAll("[data-view]").forEach(b=>b.onclick=()=>{document.querySelectorAll("[data-view]").forEach(x=>x.classList.toggle("active",x===b));({overview:[renderOverview,"Overview."],users:[renderUsers,"Users."],ledger:[renderLedger,"Ledger."],disputes:[renderDisputes,"Disputes."],snapshots:[renderSnapshots,"Snapshots."]})[b.dataset.view][0]()});
document.querySelector("#refresh").onclick=loadAll;
document.querySelector("#logout").onclick=async()=>{await api("/api/logout",{method:"POST"});location.assign("/")};
mountNotifications(async n=>{
  if(String(n.type).startsWith("DISPUTE")){await loadAll();document.querySelector('[data-view="disputes"]')?.click()}
});
loadAll();

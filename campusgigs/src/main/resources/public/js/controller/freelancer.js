import { api } from "../model/api.js";
import { guard, toast, el, openModal, confirmAction } from "./dashboard.js";

let gigs=[];
const content=document.querySelector("#view-content");
const title=document.querySelector("#view-title");

async function load(){
  try{
    gigs=await guard("freelancer");
    const ledger=await api("/api/ledger/me").catch(()=>[]);
    const profile=await api("/api/freelancer/profile").catch(()=>({bio:"",hourlyRate:0,skills:[]}));
    window.profile=profile;window.ledger=ledger;
    renderHome();
  }catch(ex){toast(ex.message)}
}
function statGrid(items){const g=el("div","stat-grid");items.forEach(i=>{const c=el("div","stat-card");c.append(el("span","",i.label),el("strong","",i.value));g.append(c)});return g}
function panel(){return el("section","panel")}
function renderHome(){
  content.replaceChildren();
  content.append(statGrid([{label:"LEVEL",value:"1+"},{label:"OPEN GIGS",value:gigs.filter(g=>g.status==="OPEN").length},{label:"ACTIVE",value:gigs.filter(g=>g.status==="IN_PROGRESS").length},{label:"COMPLETED",value:gigs.filter(g=>g.status==="COMPLETED").length}]));
  const p=panel();p.append(el("div","panel-head","PLAYER PROFILE"));
  const grid=el("div","profile-grid");const pc=el("div","profile-card");pc.append(el("div","avatar","CG"),el("h3","","Demo Freelancer"));
  pc.append(el("p","",window.profile.bio||"No bio yet."));
  const details=el("div","profile-card");details.append(el("h3","","Skills"));const tags=el("div","skill-tags");(window.profile.skills||[]).forEach(s=>tags.append(el("span","",s.skillName)));if(!tags.children.length)tags.append(el("span","","Add skills"));details.append(tags);grid.append(pc,details);p.append(grid);content.append(p);
}
function renderGigs(){
  title.textContent="Gig Street.";
  content.replaceChildren();
  const filters=el("div","filters");const search=el("input");search.placeholder="Filter gigs by title";const max=el("input");max.type="number";max.placeholder="Max reward";
  const list=el("div","gig-list");filters.append(search,max);content.append(filters);
  function paint(){
    list.replaceChildren();
    gigs.filter(g=>g.status==="OPEN"&&(g.title||"").toLowerCase().includes(search.value.toLowerCase())&&(!max.value||Number(g.budget)>=Number(max.value))).forEach(g=>{
      const row=el("div","gig-row");row.append(el("div","",g.title),el("p","",`${g.budget||0} TOKENS`),el("p","",g.deadline?String(g.deadline).slice(0,10):""),el("span","status OPEN","OPEN"));
      const actions=el("div","row-actions");const apply=el("button","","APPLY");apply.onclick=async()=>{const data=await openModal("Apply to this gig",[ {name:"coverNote",label:"Cover note",tag:"textarea",placeholder:"Explain how you would solve this"},{name:"proposedBid",label:"Proposed bid",type:"number",value:g.budget}],"Submit application");if(data){try{await api(`/api/freelancer/gigs/${g.gigId}/applications`,{method:"POST",body:JSON.stringify({coverNote:data.coverNote,proposedBid:Number(data.proposedBid)})});toast("Application submitted")}catch(e){toast(e.message)}}};actions.append(apply);row.append(actions);list.append(row);
    });
    if(!list.children.length)list.append(el("div","empty","No open gigs match this filter."));
  }
  search.oninput=paint;max.oninput=paint;content.append(list);paint();
}
function renderApps(){title.textContent="Applications.";content.replaceChildren();const p=panel();p.append(el("div","panel-head","YOUR APPLICATIONS"));p.append(el("div","empty","",""));p.lastChild.append(el("b","","•"),el("p","","Applications appear after you apply to gigs."));content.append(p)}
function renderActive(){title.textContent="Active quest.";content.replaceChildren();const p=panel();p.append(el("div","panel-head","ASSIGNED WORK"));const active=gigs.filter(g=>["IN_PROGRESS","SUBMITTED"].includes(g.status));if(!active.length)p.append(el("div","empty","No active quest right now."));
else active.forEach(g=>{const row=el("div","gig-row");row.append(el("div","",g.title),el("p","",`${g.budget||0} TOKENS`),el("span","status "+g.status,g.status));const actions=el("div","row-actions");const submit=el("button","","SUBMIT WORK");submit.onclick=async()=>{const d=await openModal("Submit work",[ {name:"notes",label:"Submission notes",tag:"textarea",required:true}],"Submit");if(d){try{await api(`/api/freelancer/gigs/${g.gigId}/submit`,{method:"POST",body:JSON.stringify(d)});toast("Work submitted");await load()}catch(e){toast(e.message)}}};actions.append(submit);row.append(actions);p.append(row)});content.append(p)}
function renderVault(){title.textContent="The vault.";content.replaceChildren();const p=panel();p.append(el("div","panel-head","LEDGER"));const ledger=window.ledger||[];if(!ledger.length)p.append(el("div","empty","No ledger events yet."));else ledger.forEach(x=>{const row=el("div","gig-row");row.append(el("div","",x.entryType||"Transaction"),el("p","",`${x.amount||0} TOKENS`),el("p","",String(x.createdAt||"").slice(0,10)));p.append(row)});content.append(p)}
function renderSkills(){title.textContent="The arsenal.";content.replaceChildren();const p=panel();p.append(el("div","panel-head","SKILLS"));const tags=el("div","skill-tags");(window.profile?.skills||[]).forEach(s=>tags.append(el("span","",s.skillName)));p.append(tags);const add=el("button","primary","Add skill");add.onclick=async()=>{const d=await openModal("Add skill",[ {name:"skill",label:"Skill name",required:true}],"Add");if(d){const names=(window.profile.skills||[]).map(s=>s.skillName);names.push(d.skill);try{await api("/api/freelancer/skills",{method:"PUT",body:JSON.stringify({skills:names})});toast("Skills updated");await load();renderSkills()}catch(e){toast(e.message)}}};p.append(add);content.append(p)}

document.querySelectorAll("[data-view]").forEach(b=>b.onclick=()=>{document.querySelectorAll("[data-view]").forEach(x=>x.classList.toggle("active",x===b));({home:[renderHome,"Welcome back."],skills:[renderSkills,"The arsenal."],gigs:[renderGigs,"Gig Street."],applications:[renderApps,"Applications."],active:[renderActive,"Active quest."],vault:[renderVault,"The vault."],disputes:[()=>{title.textContent="Disputes.";content.replaceChildren();content.append(el("div","empty","No disputes assigned to you."))},"Disputes."]})[b.dataset.view][0]()});
document.querySelector("#view-gigs").onclick=()=>document.querySelector('[data-view="gigs"]').click();
document.querySelector("#logout").onclick=async()=>{await api("/api/logout",{method:"POST"});location.assign("/")};
load();

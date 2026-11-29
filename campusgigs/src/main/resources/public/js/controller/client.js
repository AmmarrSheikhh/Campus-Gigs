import { api } from "../model/api.js";
import { guard, toast, el, openModal, confirmAction } from "./dashboard.js";

let gigs=[];const content=document.querySelector("#view-content");const title=document.querySelector("#view-title");
async function load(){try{gigs=await guard("client");renderGigs()}catch(e){toast(e.message)}}
function panel(){return el("section","panel")}
function emptyState(message){
  const state=el("div","empty");
  const mark=el("b","");
  mark.setAttribute("aria-hidden","true");
  state.append(mark,el("p","",message));
  return state;
}
function statGrid(items){const g=el("div","stat-grid");items.forEach(i=>{const c=el("div","stat-card");c.append(el("span","",i.label),el("strong","",i.value));g.append(c)});return g}
function overviewBanner(){
  const banner=el("section","client-hero");
  const copy=el("div","client-hero-copy");
  copy.append(
    el("p","","CAMPUS GIGS / CLIENT STUDIO"),
    el("h2","","Great ideas deserve great people."),
    el("p","","Post a clear brief, find student talent and keep every reward protected in escrow.")
  );
  const art=el("div","client-hero-art");
  art.setAttribute("aria-hidden","true");
  art.append(el("span","client-hero-stamp","IDEA\nTO\nIMPACT"));
  banner.append(copy,art);
  return banner;
}
function renderGigs(){
  title.textContent="My gigs.";
  content.replaceChildren();
  content.append(overviewBanner());
  content.append(statGrid([{label:"OPEN",value:gigs.filter(g=>g.status==="OPEN").length},{label:"IN PROGRESS",value:gigs.filter(g=>g.status==="IN_PROGRESS").length},{label:"SUBMITTED",value:gigs.filter(g=>g.status==="SUBMITTED").length},{label:"COMPLETED",value:gigs.filter(g=>g.status==="COMPLETED").length}]));
  const p=panel();p.append(el("div","panel-head","POSTED GIGS"));
  if(!gigs.length)p.append(emptyState("No gigs posted yet."));
  else gigs.forEach(g=>{
    const row=el("div","gig-row");
    const summary=el("div","gig-summary");
    summary.append(el("h3","",g.title),el("p","",g.description||"Campus project"));
    row.append(summary,el("p","",`${g.budget||g.budgetTokens||0} TOKENS`),el("p","",g.deadline?String(g.deadline).slice(0,10):"No deadline"),el("span","status "+g.status,g.status));
    const actions=el("div","row-actions");
    if(g.status==="OPEN"){const cancel=el("button","","CANCEL");cancel.onclick=async()=>{if(await confirmAction("Cancel this gig?",`This refunds ${(g.budget||g.budgetTokens||0)} tokens to your wallet.`,"Cancel gig")){try{await api(`/api/client/gigs/${g.gigId}`,{method:"DELETE"});toast("Gig cancelled and refunded");await load()}catch(e){toast(e.message)}}};actions.append(cancel)}
    row.append(actions);p.append(row);
  });content.append(p);
}
async function postGig(){
  title.textContent="Post a gig.";
  content.replaceChildren();
  const p=panel();p.append(el("div","panel-head","NEW GIG / ESCROW PREVIEW"));
  const form=el("div","modal-form");form.style.padding="22px";
  ["Title","Description","Reward","Deadline"].forEach((label,i)=>{const wrap=el("label","",label);const input=i===1?el("textarea",""):el("input","");input.name=["title","description","budget","deadline"][i];if(i===2)input.type="number";if(i===3)input.type="datetime-local";input.required=true;wrap.append(input);form.append(wrap)});
  const preview=el("div","split-preview","Balance 1,000 → ");preview.append(el("b","","880"));form.append(preview);
  const submit=el("button","primary","Lock escrow + post");submit.onclick=async()=>{const inputs=form.querySelectorAll("input,textarea");const data={title:inputs[0].value,description:inputs[1].value,budget:Number(inputs[2].value),deadline:inputs[3].value,skillIds:[]};if(!data.title||!data.description||!data.budget||!data.deadline){toast("Complete every field");return}try{await api("/api/client/gigs",{method:"POST",body:JSON.stringify(data)});toast("Gig posted and escrow locked");await load()}catch(e){toast(e.message)}};form.append(submit);p.append(form);content.append(p);
  const reward=form.querySelector('[name="budget"]');reward.oninput=()=>preview.replaceChildren(document.createTextNode("Preview: 1,000 → "),el("b","",String(1000-(Number(reward.value)||0))));
}
async function review(){
  title.textContent="Applicants.";
  content.replaceChildren();
  const p=panel();p.append(el("div","panel-head","APPLICATIONS"));
  if(!gigs.length){p.append(emptyState("Post a gig to receive applications."));content.append(p);return}
  for(const g of gigs.filter(x=>x.status==="OPEN")){
    try{const apps=await api(`/api/client/gigs/${g.gigId}/applications`);
      if(!apps.length)continue;
      apps.forEach((a,i)=>{const row=el("div","gig-row");row.append(el("div","",`${String(i+1).padStart(2,"0")} / Applicant ${a.freelancerId||a.applicationId}`),el("p","",a.coverNote||"No cover note"),el("p","",`${a.proposedBid||g.budget||0} TOKENS`),el("span","status "+(a.status||"PENDING"),a.status||"PENDING"));
      const actions=el("div","row-actions");const hire=el("button","","HIRE");hire.onclick=async()=>{if(await confirmAction("Hire this applicant?",`This assigns the gig and rejects all other applicants. The locked reward remains ${g.budget||0} tokens.`,"Hire applicant")){try{await api(`/api/client/gigs/${g.gigId}/applications/${a.applicationId}/hire`,{method:"POST"});toast("Applicant hired");await load()}catch(e){toast(e.message)}}};actions.append(hire);row.append(actions);p.append(row)})
    }catch(e){/* gig may have no applications */}
  }
  content.append(p);
}
function submitted(){
  title.textContent="Review work.";content.replaceChildren();
  const p=panel();p.append(el("div","panel-head","SUBMITTED GIGS"));
  const items=gigs.filter(g=>g.status==="SUBMITTED");
  if(!items.length)p.append(emptyState("No submissions waiting for review."));
  else items.forEach(g=>{const row=el("div","gig-row");row.append(el("div","",g.title),el("p","",g.submissionNotes||"No notes"),el("p","",`${g.budget||0} TOKENS`),el("span","status SUBMITTED","SUBMITTED"));const actions=el("div","row-actions");const approve=el("button","","APPROVE");approve.onclick=async()=>{if(await confirmAction("Approve this work?",`This releases ${g.budget||0} tokens to the freelancer. This cannot be undone.`,"Approve + release")){try{await api(`/api/client/gigs/${g.gigId}/approve`,{method:"POST"});toast("Escrow released");await load()}catch(e){toast(e.message)}}};const dispute=el("button","","DISPUTE");dispute.onclick=async()=>{const d=await openModal("Raise a dispute",[ {name:"reason",label:"Reason",tag:"textarea",required:true}],"Open dispute");if(d){try{await api(`/api/gigs/${g.gigId}/dispute`,{method:"POST",body:JSON.stringify(d)});toast("Dispute raised");await load()}catch(e){toast(e.message)}}};actions.append(approve,dispute);row.append(actions);p.append(row)});content.append(p);
}
async function ledger(){
  title.textContent="Activity.";content.replaceChildren();const p=panel();p.append(el("div","panel-head","LEDGER"));
  try{const entries=await api("/api/ledger/me");if(!entries.length)p.append(emptyState("No activity yet."));else entries.forEach(x=>{const row=el("div","gig-row");row.append(el("div","",x.entryType||"Ledger event"),el("p","",`${x.amount||0} TOKENS`),el("p","",String(x.createdAt||"").slice(0,10)));p.append(row)})}catch(e){p.append(emptyState(e.message))}content.append(p);
}
const viewButtons=[...document.querySelectorAll("[data-view]")];
const viewNav=document.querySelector(".dash-nav");
function moveViewSlider(button){
  if(!viewNav||!button)return;
  const navBounds=viewNav.getBoundingClientRect();
  const buttonBounds=button.getBoundingClientRect();
  viewNav.style.setProperty("--dash-nav-x",`${buttonBounds.left-navBounds.left}px`);
  viewNav.style.setProperty("--dash-nav-y",`${buttonBounds.top-navBounds.top}px`);
  viewNav.style.setProperty("--dash-nav-width",`${buttonBounds.width}px`);
  viewNav.style.setProperty("--dash-nav-height",`${buttonBounds.height}px`);
}
viewButtons.forEach(b=>b.onclick=()=>{
  viewButtons.forEach(x=>x.classList.toggle("active",x===b));
  moveViewSlider(b);
  ({gigs:[renderGigs,"My gigs."],post:[postGig,"Post a gig."],review:[review,"Applicants."],submitted:[submitted,"Review work."],ledger:[ledger,"Activity."]})[b.dataset.view][0]();
});
moveViewSlider(viewButtons.find(button=>button.classList.contains("active")));
document.querySelector("#post-gig").onclick=()=>document.querySelector('[data-view="post"]').click();
document.querySelector("#logout").onclick=async()=>{await api("/api/logout",{method:"POST"});location.assign("/")};
load();

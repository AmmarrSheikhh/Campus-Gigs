import { api } from "../model/api.js";
import { guard, toast, el, openModal, confirmAction, filterBar, feedStatus, chip, money, relativeDeadline, localIso, initials,
  ratingLine, projectCard, reviewItem, completedGigItem, section,
  mountNotifications, openBoard, renderPayments, renderDisputes, openDispute, statusLabel } from "./dashboard.js";

let gigs=[];let me=null;let skills=[];
const content=document.querySelector("#view-content");
const title=document.querySelector("#view-title");

async function load(view){
  try{
    gigs=(await guard("freelancer")).filter(g=>g.status!=="CANCELLED");
    [me,skills,window.ledger,window.profile]=await Promise.all([
      api("/api/me").catch(()=>null),
      api("/api/skills").catch(()=>[]),
      api("/api/ledger/me").catch(()=>[]),
      api("/api/freelancer/profile").catch(()=>({bio:"",hourlyRate:0,skills:[]}))
    ]);
    if(me)document.querySelector("[data-wallet]").textContent=`${money(me.tokenBalance)} tokens`;
    show(view||document.querySelector(".dash-nav button.active")?.dataset.view||"home");
  }catch(ex){toast(ex.message)}
}
function statGrid(items){const g=el("div","stat-grid");items.forEach(i=>{const c=el("div","stat-card");c.append(el("span","",i.label),el("strong","",i.value));g.append(c)});return g}
function panel(){return el("section","panel")}
function appliedIds(){return new Set(gigs.map(g=>g.gigId))}
function emptyFeed(message){const s=el("div","empty feed-empty");const b=el("b","");b.setAttribute("aria-hidden","true");s.append(b,el("p","",message));return s}

/* ---------- HOME: only open gigs posted by clients ---------- */
function renderHome(){
  title.textContent=me?.fullName?`Hey ${me.fullName.split(" ")[0]}.`:"Welcome back.";
  content.replaceChildren();
  const filters=filterBar([
    {name:"q",type:"search",label:"Search",placeholder:"Title or description"},
    {name:"skillId",type:"select",label:"Skill",options:[{value:"",label:"All skills"},...skills.map(s=>({value:s.skillId,label:s.skillName}))]},
    {name:"minBudget",type:"number",label:"Min reward",placeholder:"0"},
    {name:"maxBudget",type:"number",label:"Max reward",placeholder:"Any"},
    {name:"due",type:"select",label:"Deadline",options:[{value:"",label:"Any time"},{value:"3",label:"Within 3 days"},{value:"7",label:"Within a week"},{value:"30",label:"Within a month"}]},
    {name:"sort",type:"select",label:"Sort",options:[{value:"deadline",label:"Due soonest"},{value:"newest",label:"Newest first"},{value:"budget_desc",label:"Highest reward"},{value:"budget_asc",label:"Lowest reward"}]}
  ],v=>fetchFeed(v,1));
  const status=feedStatus("Loading gigs…");
  const grid=el("div","feed-grid");
  const more=el("button","load-more","Load more");more.type="button";more.hidden=true;
  const head=el("div","feed-head");head.append(el("h2","","Open gigs from clients"),status);
  content.append(head,filters.node,grid,more);

  let page=1;let current={};
  async function fetchFeed(values,nextPage){
    current=values;page=nextPage;
    const params=new URLSearchParams({page:String(page),pageSize:"12"});
    Object.entries(values).forEach(([k,v])=>{if(k!=="due")params.set(k,v)});
    if(values.due){const d=new Date();d.setDate(d.getDate()+Number(values.due));params.set("deadlineBefore",localIso(d))}
    if(page===1){grid.replaceChildren();status.textContent="Loading gigs…"}
    try{
      const result=await api(`/api/gigs?${params}`);
      const applied=appliedIds();
      result.items.forEach((g,i)=>grid.append(gigCard(g,applied.has(g.gigId),i)));
      status.textContent=result.totalItems?`${result.totalItems} open gig${result.totalItems===1?"":"s"}`:"No gigs match these filters";
      if(!result.totalItems)grid.append(emptyFeed("No open gigs match these filters. Try clearing some."));
      more.hidden=page>=result.totalPages;
    }catch(e){status.textContent=e.message}
  }
  more.onclick=()=>fetchFeed(current,page+1);
  fetchFeed(filters.values(),1);
}
function gigCard(g,applied,index){
  const card=el("article","feed-card");card.style.setProperty("--i",index%12);
  const top=el("div","feed-card-top");
  top.append(el("span","feed-reward",`${money(g.budget)} tokens`),el("span","feed-due"+(relativeDeadline(g.deadline).startsWith("Due in")?"":" urgent"),relativeDeadline(g.deadline)));
  const body=el("div","feed-card-body");
  body.append(el("h3","",g.title),el("p","",g.description||"No description provided."));
  const tags=el("div","chips");(g.skills||[]).forEach(s=>tags.append(chip(s.name||s.skillName)));
  if(!tags.children.length)tags.append(chip("Any skill","muted"));
  const foot=el("div","feed-card-foot");
  foot.append(el("span","feed-meta",`Posted ${String(g.createdAt||"").slice(0,10)}`));
  const apply=el("button","feed-action",applied?"Applied ✓":"Apply");apply.type="button";
  if(applied)apply.disabled=true;
  apply.onclick=async()=>{
    const data=await openModal(`Apply: ${g.title}`,[
      {name:"coverNote",label:"Cover note",tag:"textarea",placeholder:"Explain how you would solve this"},
      {name:"proposedBid",label:"Proposed bid (tokens)",type:"number",value:g.budget,required:false}
    ],"Review application");
    if(!data)return;
    const bid=data.proposedBid?Number(data.proposedBid):null;
    if(!await confirmAction("Send this application?",`You're applying to "${g.title}"${bid?` with a bid of ${money(bid)} tokens`:""}. The client will see your cover note and profile.`,"Send application"))return;
    try{
      await api(`/api/freelancer/gigs/${g.gigId}/applications`,{method:"POST",body:JSON.stringify({coverNote:data.coverNote,proposedBid:bid})});
      toast("Application submitted");apply.textContent="Applied ✓";apply.disabled=true;
      gigs=(await api("/api/me/gigs").catch(()=>gigs)).filter(x=>x.status!=="CANCELLED");
    }catch(e){toast(e.message)}
  };
  foot.append(apply);
  card.append(top,body,tags,foot);
  return card;
}

/* ---------- PROFILE (stats, bio, rate, skills) ---------- */
function renderProfile(){
  title.textContent="Your profile.";
  content.replaceChildren();
  const mine=gigs.filter(g=>me&&g.assignedFreelancerId===me.userId);
  content.append(statGrid([
    {label:"APPLIED",value:gigs.filter(g=>g.status==="OPEN").length},
    {label:"ACTIVE",value:mine.filter(g=>g.status==="IN_PROGRESS").length},
    {label:"SUBMITTED",value:mine.filter(g=>g.status==="SUBMITTED").length},
    {label:"COMPLETED",value:mine.filter(g=>g.status==="COMPLETED").length}
  ]));
  const profile=window.profile||{bio:"",hourlyRate:0,skills:[]};
  const p=panel();p.append(el("div","panel-head","PLAYER PROFILE"));
  const grid=el("div","profile-grid");
  const pc=el("div","profile-card");
  pc.append(el("div","avatar",initials(me?.fullName)),el("h3","",me?.fullName||"Freelancer"),el("p","",profile.bio||"No bio yet. Clients see this on the talent list."),el("p","feed-meta",`Rate: ${money(profile.hourlyRate)} tokens / hr`));
  const edit=el("button","primary","Edit profile");edit.type="button";edit.style.marginTop="12px";
  edit.onclick=async()=>{
    const d=await openModal("Edit profile",[
      {name:"bio",label:"Bio",tag:"textarea",value:profile.bio||"",placeholder:"What do you do best?",required:false},
      {name:"hourlyRate",label:"Hourly rate (tokens)",type:"number",value:profile.hourlyRate||0}
    ],"Save profile");
    if(!d)return;
    if(!await confirmAction("Save profile changes?","Clients will see your updated bio and rate right away.","Save changes"))return;
    try{await api("/api/freelancer/profile",{method:"PUT",body:JSON.stringify({bio:d.bio,hourlyRate:Number(d.hourlyRate),skills:(profile.skills||[]).map(s=>s.skillName)})});toast("Profile updated");await load("profile")}catch(e){toast(e.message)}
  };
  pc.append(edit);
  const details=el("div","profile-card");details.append(el("h3","","Skills"));
  const tags=el("div","skill-tags");(profile.skills||[]).forEach(s=>tags.append(el("span","",s.skillName)));
  if(!tags.children.length)tags.append(el("span","","No skills yet"));
  const editSkills=el("button","primary","Edit skills");editSkills.type="button";editSkills.style.margin="0 16px 16px";
  editSkills.onclick=async()=>{
    const current=(profile.skills||[]).map(s=>s.skillName).join(", ");
    const d=await openModal("Edit skills",[{name:"skills",label:"Skills (comma separated)",value:current,placeholder:"Java, Figma, SQL",required:false}],"Review skills");
    if(!d)return;
    const names=[...new Set(d.skills.split(",").map(s=>s.trim()).filter(Boolean))];
    if(!await confirmAction("Update your skills?",names.length?`Your skills will be: ${names.join(", ")}.`:"This removes all skills from your profile.","Update skills"))return;
    try{await api("/api/freelancer/skills",{method:"PUT",body:JSON.stringify({skills:names})});toast("Skills updated");await load("profile")}catch(e){toast(e.message)}
  };
  details.append(tags,editSkills);grid.append(pc,details);p.append(grid);content.append(p);
}

/* ---------- PROJECTS (portfolio shown to clients) ---------- */
async function renderProjects(){
  title.textContent="Portfolio.";
  content.replaceChildren();
  const head=el("div","feed-head");head.append(el("h2","","Your portfolio"),feedStatus("Clients see these on your profile"));
  const add=el("button","primary","Add project");add.type="button";add.onclick=()=>editProject();
  head.append(add);
  content.append(head);
  let showcase;
  try{showcase=await api("/api/freelancer/showcase")}catch(e){content.append(emptyFeed(e.message));return}

  const projects=section("Portfolio projects");
  const grid=el("div","project-grid");
  showcase.projects.forEach(p=>{
    const actions=el("div","project-actions");
    const editBtn=el("button","small-button","Edit");editBtn.type="button";editBtn.onclick=()=>editProject(p);
    const del=el("button","small-button","Delete");del.type="button";
    del.onclick=async()=>{if(await confirmAction("Delete this project?",`"${p.title}" will be removed from your portfolio.`,"Delete project")){try{await api(`/api/freelancer/projects/${p.projectId}`,{method:"DELETE"});toast("Project deleted");renderProjects()}catch(e){toast(e.message)}}};
    actions.append(editBtn,del);
    grid.append(projectCard(p,actions));
  });
  if(!showcase.projects.length)grid.append(emptyFeed("No projects yet. Add your best work so clients can see what you've built."));
  projects.append(grid);

  const done=section("Completed on Campus Gigs");
  if(showcase.completedGigs.length)showcase.completedGigs.forEach(g=>done.append(completedGigItem(g)));
  else done.append(el("p","feed-count","Gigs you finish here appear automatically."));

  const reviews=section("Client reviews",ratingLine(showcase.rating,showcase.reviewCount));
  if(showcase.reviews.length)showcase.reviews.forEach(r=>reviews.append(reviewItem(r)));
  else reviews.append(el("p","feed-count","Reviews appear after clients approve your work."));

  content.append(projects,done,reviews);
}
async function editProject(p){
  const d=await openModal(p?"Edit project":"Add project",[
    {name:"title",label:"Title",value:p?.title||"",placeholder:"Robotics club website"},
    {name:"description",label:"What did you build?",tag:"textarea",value:p?.description||"",required:false},
    {name:"tech",label:"Tech / tools (comma separated)",value:(p?.tech||[]).join(", "),placeholder:"React, Figma",required:false},
    {name:"projectUrl",label:"Link (optional)",type:"url",value:p?.projectUrl||"",placeholder:"https://…",required:false},
    {name:"completedOn",label:"Completed on (optional)",type:"date",value:p?.completedOn||"",required:false}
  ],p?"Review changes":"Review project");
  if(!d)return;
  if(!await confirmAction(p?"Save project changes?":"Add this project?",`"${d.title}" will ${p?"be updated on":"appear in"} your public portfolio.`,p?"Save changes":"Add project"))return;
  const body={title:d.title,description:d.description,projectUrl:d.projectUrl||null,tech:d.tech.split(",").map(s=>s.trim()).filter(Boolean),completedOn:d.completedOn||null};
  try{
    await api(p?`/api/freelancer/projects/${p.projectId}`:"/api/freelancer/projects",{method:p?"PUT":"POST",body:JSON.stringify(body)});
    toast(p?"Project updated":"Project added");renderProjects();
  }catch(e){toast(e.message)}
}

/* ---------- APPLICATIONS (+ hire requests from clients) ---------- */
async function renderApps(){
  title.textContent="Applications.";content.replaceChildren();
  const req=panel();req.append(el("div","panel-head","HIRE REQUESTS FROM CLIENTS"));
  content.append(req);
  try{
    const requests=await api("/api/freelancer/hire-requests");
    if(!requests.length)req.append(emptyFeed("No hire requests right now. Clients can invite you from the talent list."));
    requests.forEach(r=>{
      const row=el("div","gig-row");
      const who=el("div","gig-summary");who.append(el("h3","",r.gigTitle),el("p","",`${r.clientName} wants to hire you · ${relativeDeadline(r.deadline)}`));
      row.append(who,el("p","",`${money(r.budget)} TOKENS`),el("span","status OPEN","REQUEST"));
      const actions=el("div","row-actions");
      const accept=el("button","","ACCEPT");
      accept.onclick=async()=>{if(!await confirmAction("Accept this gig?",`You'll be assigned to "${r.gigTitle}" for ${money(r.budget)} tokens and it moves to Active quest.`,"Accept gig"))return;try{await api(`/api/freelancer/hire-requests/${r.requestId}/accept`,{method:"POST"});toast("Gig accepted. It's in Active quest now");await load("active")}catch(e){toast(e.message);renderApps()}};
      const decline=el("button","","DECLINE");
      decline.onclick=async()=>{if(!await confirmAction("Decline this request?",`${r.clientName} will be told you declined "${r.gigTitle}".`,"Decline"))return;try{await api(`/api/freelancer/hire-requests/${r.requestId}/decline`,{method:"POST"});toast("Request declined");renderApps()}catch(e){toast(e.message)}};
      actions.append(accept,decline);row.append(actions);req.append(row);
    });
  }catch(e){req.append(emptyFeed(e.message))}
  const p=panel();p.append(el("div","panel-head","YOUR APPLICATIONS"));
  const pending=gigs.filter(g=>g.status==="OPEN");
  if(!pending.length)p.append(emptyFeed("Applications appear after you apply to gigs on Home."));
  else pending.forEach(g=>{const row=el("div","gig-row");row.append(el("div","",g.title),el("p","",`${money(g.budget)} TOKENS`),el("p","",relativeDeadline(g.deadline)),el("span","status OPEN","PENDING"));p.append(row)});
  content.append(p);
}

/* ---------- ACTIVE QUEST: click a quest to open its board ---------- */
function renderActive(){
  title.textContent="Active quest.";content.replaceChildren();
  const p=panel();p.append(el("div","panel-head","ASSIGNED WORK · CLICK A QUEST TO OPEN ITS BOARD"));
  const active=gigs.filter(g=>["IN_PROGRESS","SUBMITTED","DISPUTED"].includes(g.status)&&me&&g.assignedFreelancerId===me.userId);
  if(!active.length)p.append(emptyFeed("No active quest right now."));
  else active.forEach(g=>{
    const row=el("div","gig-row clickable");row.tabIndex=0;row.setAttribute("role","button");row.setAttribute("aria-label",`Open board for ${g.title}`);
    const summary=el("div","gig-summary");summary.append(el("h3","",g.title),el("p","",relativeDeadline(g.deadline)));
    row.append(summary,el("p","",`${money(g.budget)} TOKENS`),el("span","status "+g.status,statusLabel(g.status)));
    row.onclick=e=>{if(!e.target.closest("button"))openBoard(g.gigId)};
    row.onkeydown=e=>{if((e.key==="Enter"||e.key===" ")&&e.target===row){e.preventDefault();openBoard(g.gigId)}};
    const actions=el("div","row-actions");
    const board=el("button","","BOARD");board.onclick=()=>openBoard(g.gigId);actions.append(board);
    if(["IN_PROGRESS","SUBMITTED"].includes(g.status)){
      const dispute=el("button","","DISPUTE");dispute.onclick=()=>openDispute(g,()=>load("active"));actions.append(dispute);
    }
    if(g.status==="IN_PROGRESS"){
      const submit=el("button","","SUBMIT WORK");
      submit.onclick=async()=>{
        const d=await openModal("Submit work",[{name:"notes",label:"Submission notes",tag:"textarea",required:true}],"Review submission");
        if(!d)return;
        if(!await confirmAction("Submit this work?",`The client will review "${g.title}" and release ${money(g.budget)} tokens when they approve it. You can't edit the submission afterwards.`,"Submit work"))return;
        try{await api(`/api/freelancer/gigs/${g.gigId}/submit`,{method:"POST",body:JSON.stringify(d)});toast("Work submitted");await load("active")}catch(e){toast(e.message)}
      };
      actions.append(submit);
    }
    row.append(actions);p.append(row);
  });
  content.append(p);
}
function renderPaymentsView(){
  title.textContent="Payments.";content.replaceChildren();
  renderPayments(content,gigs.filter(g=>me&&g.assignedFreelancerId===me.userId),{role:"freelancer"});
}
function renderDisputesView(){title.textContent="Disputes.";content.replaceChildren();renderDisputes(content)}

const views={home:renderHome,profile:renderProfile,projects:renderProjects,applications:renderApps,active:renderActive,payments:renderPaymentsView,disputes:renderDisputesView};
function show(view){
  document.querySelectorAll("[data-view]").forEach(x=>x.classList.toggle("active",x.dataset.view===view));
  (views[view]||renderHome)();
}
document.querySelectorAll("[data-view]").forEach(b=>b.onclick=()=>show(b.dataset.view));
document.querySelector("#view-gigs").onclick=()=>show("home");
document.querySelector("#logout").onclick=async()=>{await api("/api/logout",{method:"POST"});location.assign("/")};
mountNotifications(async n=>{
  const target={HIRE_REQUEST:"applications",HIRED:"active",BOARD_CARD:"active",WORK_APPROVED:"payments",NEW_REVIEW:"projects",
    DISPUTE_OPENED:"disputes",DISPUTE_RESOLVED:"disputes",DISPUTE_ESCALATED:"disputes"}[n.type]||"home";
  await load(target);
  if(n.type==="BOARD_CARD"&&n.gigId)openBoard(n.gigId);
});
load("home");

import { api } from "../model/api.js";
import { guard, toast, el, openModal, confirmAction, filterBar, feedStatus, chip, money, initials,
  stars, ratingLine, projectCard, reviewItem, completedGigItem, section,
  mountNotifications, openBoard, renderPayments, renderDisputes, openDispute, statusLabel, relativeDeadline,
  clientRatingText, clientReviewItem, avatar, mountProfileChip, resumeSection } from "./dashboard.js";
import { renderMessages, mountChatBadge } from "./chat.js";

let gigs=[];let skills=[];let reviewed=new Set();let me=null;let chatTarget=null;
const chatBadge=mountChatBadge(document.querySelector('[data-view="messages"]'));
/* Opens Messages with this person selected. */
function messageUser(userId,fullName,role){chatTarget={userId,fullName,role};selectView("messages")}
const content=document.querySelector("#view-content");const title=document.querySelector("#view-title");
async function load(view){
  try{
    gigs=(await guard("client")).filter(g=>g.status!=="CANCELLED");
    const [s,r,m]=await Promise.all([api("/api/skills").catch(()=>[]),api("/api/client/reviews").catch(()=>[]),api("/api/me").catch(()=>null)]);
    skills=s;reviewed=new Set(r);me=m;
    if(me){document.querySelector("[data-wallet]").textContent=`${money(me.tokenBalance)} tokens`;mountProfileChip(me)}
    selectView(view||document.querySelector(".dash-nav button.active")?.dataset.view||"home");
  }catch(e){toast(e.message)}
}

/* ---------- HOME: freelancers available to hire ---------- */
function renderHome(){
  title.textContent="Find talent.";
  content.replaceChildren();
  content.append(overviewBanner());
  const filters=filterBar([
    {name:"q",type:"search",label:"Search",placeholder:"Name, bio or skill"},
    {name:"skillId",type:"select",label:"Skill",options:[{value:"",label:"All skills"},...skills.map(s=>({value:s.skillId,label:s.skillName}))]},
    {name:"maxRate",type:"number",label:"Max rate / hr",placeholder:"Any"},
    {name:"minRating",type:"select",label:"Rating",options:[{value:"",label:"Any rating"},{value:"3",label:"3★ and up"},{value:"4",label:"4★ and up"},{value:"4.5",label:"4.5★ and up"}]},
    {name:"sort",type:"select",label:"Sort",options:[{value:"rating",label:"Top rated"},{value:"rate_asc",label:"Lowest rate"},{value:"rate_desc",label:"Highest rate"},{value:"newest",label:"Newest members"}]}
  ],fetchTalent);
  const status=feedStatus("Loading freelancers…");
  const head=el("div","feed-head");head.append(el("h2","","Freelancers you can hire"),status);
  const grid=el("div","feed-grid");
  content.append(head,filters.node,grid);
  async function fetchTalent(values){
    grid.replaceChildren();status.textContent="Loading freelancers…";
    try{
      const people=await api(`/api/client/freelancers?${new URLSearchParams(values)}`);
      people.forEach((f,i)=>grid.append(talentCard(f,i)));
      status.textContent=people.length?`${people.length} freelancer${people.length===1?"":"s"} available · tap a card to see their profile`:"No freelancers match these filters";
      if(!people.length)grid.append(emptyState("No freelancers match these filters. Try clearing some."));
    }catch(e){status.textContent=e.message}
  }
  fetchTalent(filters.values());
}
function cardRating(rating){const r=Number(rating||0);return r?`${stars(r)} ${r.toFixed(1)}`:"New"}
function talentCard(f,index){
  const card=el("article","feed-card talent-card");card.style.setProperty("--i",index%12);
  card.tabIndex=0;card.setAttribute("role","button");card.setAttribute("aria-label",`View ${f.fullName}'s profile`);
  const top=el("div","talent-top");
  const who=el("div","talent-who");who.append(el("h3","",f.fullName),el("span","talent-rating",cardRating(f.rating)));
  top.append(avatar(f.userId,f.fullName,"talent-avatar"),who);
  const body=el("div","feed-card-body");body.append(el("p","",f.bio||"This freelancer hasn't written a bio yet."));
  const tags=el("div","chips");(f.skills||[]).forEach(s=>tags.append(chip(s.skillName)));
  if(!tags.children.length)tags.append(chip("No skills listed","muted"));
  const foot=el("div","feed-card-foot");
  foot.append(el("span","feed-reward",Number(f.hourlyRate)?`${money(f.hourlyRate)} tokens / hr`:"Rate on request"));
  const hire=el("button","feed-action","Hire");hire.type="button";
  hire.onclick=e=>{e.stopPropagation();hireFreelancer(f)};
  foot.append(hire);
  card.append(top,body,tags,foot);
  card.onclick=()=>openProfile(f.userId);
  card.onkeydown=e=>{if((e.key==="Enter"||e.key===" ")&&e.target===card){e.preventDefault();openProfile(f.userId)}};
  return card;
}

/* ---------- Freelancer profile panel ---------- */
async function openProfile(freelancerId){
  const backdrop=el("div","drawer-backdrop");
  const drawer=el("aside","profile-drawer");drawer.setAttribute("role","dialog");drawer.setAttribute("aria-modal","true");
  const close=el("button","drawer-close","×");close.type="button";close.setAttribute("aria-label","Close profile");
  drawer.append(close,el("p","feed-count","Loading profile…"));
  backdrop.append(drawer);document.body.append(backdrop);
  requestAnimationFrame(()=>backdrop.classList.add("open"));
  const dismiss=()=>{backdrop.classList.remove("open");document.removeEventListener("keydown",onKey);setTimeout(()=>backdrop.remove(),300)};
  const onKey=e=>{if(e.key==="Escape")dismiss()};
  document.addEventListener("keydown",onKey);
  close.onclick=dismiss;backdrop.onclick=e=>{if(e.target===backdrop)dismiss()};
  close.focus();
  let s;
  try{s=await api(`/api/client/freelancers/${freelancerId}`)}catch(e){drawer.replaceChildren(close,el("p","feed-count",e.message));return}

  const header=el("header","drawer-header");
  const who=el("div","drawer-who");
  who.append(el("h2","",s.fullName),el("p","drawer-rating",ratingLine(s.rating,s.reviewCount)));
  const meta=el("div","drawer-meta");
  meta.append(chip(Number(s.hourlyRate)?`${money(s.hourlyRate)} tokens / hr`:"Rate on request"),chip(`Member since ${String(s.memberSince||"").slice(0,7)}`),chip(`${s.completedGigs.length} gig${s.completedGigs.length===1?"":"s"} completed`));
  who.append(meta);
  header.append(avatar(s.userId,s.fullName,"talent-avatar drawer-avatar"),who);
  const hire=el("button","feed-action","Hire for a gig");hire.type="button";
  hire.onclick=()=>{dismiss();hireFreelancer({userId:s.userId,fullName:s.fullName})};
  const message=el("button","small-button","Message "+s.fullName.split(" ")[0]);message.type="button";
  message.style.cssText="width:100%;height:42px;margin-top:8px";
  message.onclick=()=>{dismiss();messageUser(s.userId,s.fullName,"FREELANCER")};

  const about=section("About");about.append(el("p","drawer-bio",s.bio||"This freelancer hasn't written a bio yet."));
  const skillSec=section("Skills");const tags=el("div","chips");(s.skills||[]).forEach(x=>tags.append(chip(x.name)));
  if(!tags.children.length)tags.append(chip("No skills listed","muted"));skillSec.append(tags);

  const projects=section("Past projects");
  const pg=el("div","project-grid");s.projects.forEach(p=>pg.append(projectCard(p)));
  if(!s.projects.length)pg.append(el("p","feed-count","No portfolio projects yet."));
  projects.append(pg);

  const done=section("Completed on Campus Gigs");
  if(s.completedGigs.length)s.completedGigs.forEach(g=>done.append(completedGigItem(g)));
  else done.append(el("p","feed-count","No completed gigs on Campus Gigs yet."));

  const rev=section("Reviews",ratingLine(s.rating,s.reviewCount));
  if(s.reviews.length)s.reviews.forEach(r=>rev.append(reviewItem(r)));
  else rev.append(el("p","feed-count","No reviews yet."));

  drawer.replaceChildren(close,header,hire,message,about,skillSec,resumeSection(s.userId),projects,done,rev);
}

async function hireFreelancer(f){
  const open=gigs.filter(g=>g.status==="OPEN");
  if(!open.length){toast("Post a gig first, then you can hire for it.");selectView("post");return}
  const d=await openModal(`Hire ${f.fullName}`,[{name:"gigId",label:"Which gig?",tag:"select",options:open.map(g=>({value:g.gigId,label:`${g.title} · ${money(g.budget)} tokens`}))}],"Continue");
  if(!d)return;
  const gig=open.find(g=>String(g.gigId)===String(d.gigId));
  if(!await confirmAction(`Send a hire request to ${f.fullName}?`,`${f.fullName} will be notified and can accept or decline "${gig.title}". If they accept, the gig starts and the ${money(gig.budget)} token reward stays in escrow until you approve the work.`,"Send request"))return;
  try{await api(`/api/client/gigs/${gig.gigId}/hire-requests/${f.userId}`,{method:"POST"});toast(`Hire request sent to ${f.fullName}`)}catch(e){toast(e.message)}
}

/* Pay = approve the submitted work and release escrow. Returns true when paid. */
async function payFreelancer(g){
  if(!await confirmAction("Approve and pay?",`This releases ${money(g.budget)} tokens to the freelancer for "${g.title}". It can't be undone.`,"Approve + pay"))return false;
  try{await api(`/api/client/gigs/${g.gigId}/approve`,{method:"POST"});toast("Payment released. Marked as paid");await load();leaveReview(g);return true}catch(e){toast(e.message);return false}
}

/* ---------- Reviews ---------- */
async function leaveReview(g){
  const d=await openModal(`Review: ${g.title}`,[
    {name:"rating",label:"Rating",tag:"select",options:[5,4,3,2,1].map(n=>({value:n,label:`${"★".repeat(n)}${"☆".repeat(5-n)}  ${n}/5`}))},
    {name:"comment",label:"Comment (optional)",tag:"textarea",placeholder:"How was working with this freelancer?",required:false}
  ],"Review rating");
  if(!d)return;
  if(!await confirmAction("Post this review?",`You're giving ${d.rating}/5 for "${g.title}". Reviews appear on the freelancer's public profile and can't be edited later.`,"Post review"))return;
  try{await api(`/api/client/gigs/${g.gigId}/review`,{method:"POST",body:JSON.stringify({rating:Number(d.rating),comment:d.comment})});toast("Review posted");await load()}catch(e){toast(e.message)}
}

/* ---------- Shared bits ---------- */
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

/* ---------- MY GIGS (cancelled gigs are hidden) ---------- */
function renderGigs(){
  title.textContent="My gigs.";
  content.replaceChildren();
  content.append(statGrid([{label:"OPEN",value:gigs.filter(g=>g.status==="OPEN").length},{label:"IN PROGRESS",value:gigs.filter(g=>g.status==="IN_PROGRESS").length},{label:"SUBMITTED",value:gigs.filter(g=>g.status==="SUBMITTED").length},{label:"COMPLETED",value:gigs.filter(g=>g.status==="COMPLETED").length}]));
  const p=panel();p.append(el("div","panel-head","POSTED GIGS"));
  if(!gigs.length)p.append(emptyState("No gigs posted yet."));
  else gigs.forEach(g=>{
    const row=el("div","gig-row");
    const summary=el("div","gig-summary");
    summary.append(el("h3","",g.title),el("p","",g.description||"Campus project"));
    row.append(summary,el("p","",`${money(g.budget)} TOKENS`),el("p","",g.deadline?String(g.deadline).slice(0,10):"No deadline"),el("span","status "+g.status,g.status.replace("_"," ")));
    const actions=el("div","row-actions");
    if(g.status==="OPEN"){
      const cancel=el("button","","CANCEL");
      cancel.onclick=async()=>{if(await confirmAction("Cancel this gig?",`"${g.title}" will be removed and ${money(g.budget)} tokens refunded to your wallet.`,"Cancel gig")){try{await api(`/api/client/gigs/${g.gigId}`,{method:"DELETE"});toast("Gig cancelled and refunded");await load()}catch(e){toast(e.message)}}};
      actions.append(cancel);
    }
    if(g.assignedFreelancerId){
      const who=el("button","","FREELANCER");who.onclick=()=>openProfile(g.assignedFreelancerId);actions.append(who);
      const msg=el("button","","MESSAGE");msg.onclick=()=>messageUser(g.assignedFreelancerId,"Your freelancer","FREELANCER");actions.append(msg);
      const board=el("button","","BOARD");board.onclick=()=>openBoard(g.gigId);actions.append(board);
    }
    if(["IN_PROGRESS","SUBMITTED"].includes(g.status)){
      const dispute=el("button","","DISPUTE");dispute.onclick=()=>openDispute(g,()=>load());actions.append(dispute);
    }
    if(g.status==="COMPLETED"){
      if(reviewed.has(g.gigId))actions.append(el("span","status COMPLETED","REVIEWED"));
      else{const rv=el("button","","REVIEW");rv.onclick=()=>leaveReview(g);actions.append(rv)}
    }
    row.append(actions);p.append(row);
  });content.append(p);
}

/* ---------- POST A GIG (with confirmation) ---------- */
async function postGig(){
  title.textContent="Post a gig.";
  content.replaceChildren();
  const balance=Number(me?.tokenBalance||0);
  const p=panel();p.append(el("div","panel-head","NEW GIG / ESCROW PREVIEW"));
  const form=el("div","modal-form post-form");
  const field=(label,input,hint)=>{const wrap=el("label","",label);wrap.append(input);if(hint)wrap.append(el("small","field-hint",hint));form.append(wrap);return input};
  const titleInput=field("Title",Object.assign(el("input"),{maxLength:160,placeholder:"e.g. Design a poster for the robotics club"}));
  const descInput=field("Description",Object.assign(el("textarea"),{placeholder:"What needs to be done, what you'll provide, and what the finished work looks like"}));
  const reward=field("Reward (tokens)",Object.assign(el("input"),{type:"number",min:"1",step:"1",placeholder:"e.g. 150"}),"This amount is locked in escrow now and paid to the freelancer when you approve the work.");

  // Deadline: separate date and time pickers so it's obvious what to enter.
  const pad=n=>String(n).padStart(2,"0");
  const ymd=d=>`${d.getFullYear()}-${pad(d.getMonth()+1)}-${pad(d.getDate())}`;
  const week=new Date();week.setDate(week.getDate()+7);
  const dateInput=Object.assign(el("input"),{type:"date",min:ymd(new Date()),value:ymd(week)});
  const timeInput=Object.assign(el("input"),{type:"time",value:"17:00",step:"60"});
  const deadlineBox=el("div","deadline-fields");
  const dl=el("label","","Deadline date");dl.append(dateInput,el("small","field-hint","Day the work is due · pick from the calendar (format: day / month / year)"));
  const tl=el("label","","Deadline time");tl.append(timeInput,el("small","field-hint","Time on that day, 24-hour clock · e.g. 17:00 = 5:00 PM"));
  deadlineBox.append(dl,tl);form.append(deadlineBox);
  const due=el("p","deadline-preview");due.setAttribute("aria-live","polite");form.append(due);
  const deadlineValue=()=>dateInput.value&&timeInput.value?`${dateInput.value}T${timeInput.value}:00`:"";
  const paintDue=()=>{
    const v=deadlineValue();
    if(!v){due.textContent="Choose both a date and a time for the deadline.";due.classList.add("invalid");return}
    const d=new Date(v);const late=d<=new Date();
    due.classList.toggle("invalid",late);
    due.textContent=late?"That time has already passed. Pick a deadline in the future."
      :`Due: ${d.toLocaleString(undefined,{weekday:"long",day:"numeric",month:"long",year:"numeric",hour:"numeric",minute:"2-digit"})} · ${relativeDeadline(v).toLowerCase()}`;
  };
  dateInput.oninput=paintDue;timeInput.oninput=paintDue;paintDue();

  const preview=el("div","split-preview");form.append(preview);
  const paint=()=>{const r=Number(reward.value)||0;preview.replaceChildren(document.createTextNode(`Wallet ${money(balance)} → `),el("b","",money(balance-r)),document.createTextNode(" tokens after locking the reward"))};
  reward.oninput=paint;paint();
  const error=el("p","form-error");error.setAttribute("role","alert");form.append(error);
  const submit=el("button","primary","Lock escrow + post");
  submit.onclick=async()=>{
    const data={title:titleInput.value.trim(),description:descInput.value.trim(),budget:Number(reward.value),deadline:deadlineValue(),skillIds:[]};
    error.textContent="";
    if(!data.title||!data.description||!data.budget){error.textContent="Fill in the title, description and reward before posting.";toast("Complete every field");return}
    if(!data.deadline){error.textContent="Choose a deadline date and time.";return}
    if(new Date(data.deadline)<=new Date()){error.textContent="The deadline must be in the future.";return}
    if(data.budget>balance){
      error.replaceChildren(document.createTextNode(`The reward is more than your wallet balance (${money(balance)} tokens). `));
      const buy=el("button","small-button","Buy tokens");buy.type="button";buy.onclick=()=>selectView("payments");error.append(buy);
      return;
    }
    const dueText=new Date(data.deadline).toLocaleString(undefined,{day:"numeric",month:"short",year:"numeric",hour:"numeric",minute:"2-digit"});
    if(!await confirmAction("Post this gig?",`"${data.title}" goes live for freelancers, due ${dueText}. ${money(data.budget)} tokens are locked in escrow (wallet → ${money(balance-data.budget)}). You can cancel for a refund while it's open.`,"Post gig"))return;
    try{await api("/api/client/gigs",{method:"POST",body:JSON.stringify(data)});toast("Gig posted and escrow locked");await load("gigs")}catch(e){error.textContent=e.message;toast(e.message)}
  };
  form.append(submit);p.append(form);content.append(p);
}

/* ---------- APPLICANTS ---------- */
async function review(){
  title.textContent="Applicants.";
  content.replaceChildren();
  const p=panel();p.append(el("div","panel-head","APPLICATIONS"));
  if(!gigs.length){p.append(emptyState("Post a gig to receive applications."));content.append(p);return}
  let any=false;
  for(const g of gigs.filter(x=>x.status==="OPEN")){
    try{const apps=await api(`/api/client/gigs/${g.gigId}/applications`);
      if(!apps.length)continue;any=true;
      apps.forEach(a=>{const row=el("div","gig-row");
        const who=el("div","gig-summary");who.append(el("h3","",a.freelancerName||`Applicant ${a.freelancerId}`),el("p","",`For: ${g.title}`));
        row.append(who,el("p","",a.coverNote||"No cover note"),el("p","",`${money(a.proposedBid||g.budget)} TOKENS`),el("span","status "+(a.status||"PENDING"),a.status||"PENDING"));
        const actions=el("div","row-actions");
        const view=el("button","","PROFILE");view.onclick=()=>openProfile(a.freelancerId);
        const msg=el("button","","MESSAGE");msg.onclick=()=>messageUser(a.freelancerId,a.freelancerName||"Applicant","FREELANCER");
        const hire=el("button","","HIRE");hire.onclick=async()=>{if(await confirmAction(`Hire ${a.freelancerName||"this applicant"}?`,`This assigns "${g.title}" and declines all other applicants. The locked reward remains ${money(g.budget)} tokens.`,"Hire applicant")){try{await api(`/api/client/gigs/${g.gigId}/applications/${a.applicationId}/hire`,{method:"POST"});toast("Applicant hired");await load()}catch(e){toast(e.message)}}};
        actions.append(view,msg,hire);row.append(actions);p.append(row)})
    }catch(e){/* gig may have no applications */}
  }
  if(!any)p.append(emptyState("No applications yet. Freelancers will appear here when they apply."));
  content.append(p);
}

/* ---------- REVIEW WORK: projects your hired freelancers are working on ---------- */
function submitted(){
  title.textContent="Review work.";content.replaceChildren();
  const p=panel();p.append(el("div","panel-head","HIRED PROJECTS · CLICK ONE TO OPEN ITS BOARD"));
  const items=gigs.filter(g=>["IN_PROGRESS","SUBMITTED","DISPUTED"].includes(g.status));
  if(!items.length)p.append(emptyState("No projects in progress. Hire a freelancer to get started."));
  else items.forEach(g=>{
    const row=el("div","gig-row clickable");row.tabIndex=0;row.setAttribute("role","button");row.setAttribute("aria-label",`Open board for ${g.title}`);
    const summary=el("div","gig-summary");
    summary.append(el("h3","",g.title),el("p","",g.status==="SUBMITTED"?`Submitted: ${g.submissionNotes||"No notes"}`:relativeDeadline(g.deadline)));
    row.append(summary,el("p","",`${money(g.budget)} TOKENS`),el("span","status "+g.status,statusLabel(g.status)));
    row.onclick=e=>{if(!e.target.closest("button"))openBoard(g.gigId)};
    row.onkeydown=e=>{if((e.key==="Enter"||e.key===" ")&&e.target===row){e.preventDefault();openBoard(g.gigId)}};
    const actions=el("div","row-actions");
    const board=el("button","","BOARD");board.onclick=()=>openBoard(g.gigId);actions.append(board);
    const msg=el("button","","MESSAGE");msg.onclick=()=>messageUser(g.assignedFreelancerId,"Your freelancer","FREELANCER");actions.append(msg);
    if(g.status==="SUBMITTED"){const approve=el("button","","APPROVE + PAY");approve.onclick=()=>payFreelancer(g);actions.append(approve)}
    if(["IN_PROGRESS","SUBMITTED"].includes(g.status)){const dispute=el("button","","DISPUTE");dispute.onclick=()=>openDispute(g,()=>load());actions.append(dispute)}
    row.append(actions);p.append(row);
  });
  content.append(p);
}

/* ---------- ACTIVITY: current and past projects ---------- */
function activity(){
  title.textContent="Activity.";content.replaceChildren();
  const groups=[
    ["CURRENT PROJECTS",gigs.filter(g=>["OPEN","IN_PROGRESS","SUBMITTED","DISPUTED"].includes(g.status)),"No current projects. Post a gig to start one."],
    ["PAST PROJECTS",gigs.filter(g=>g.status==="COMPLETED"),"Completed projects will show up here."]
  ];
  groups.forEach(([label,list,empty])=>{
    const p=panel();p.append(el("div","panel-head",label));
    if(!list.length)p.append(emptyState(empty));
    list.forEach(g=>{
      const row=el("div","gig-row");
      const summary=el("div","gig-summary");summary.append(el("h3","",g.title),el("p","",`Posted ${String(g.createdAt||"").slice(0,10)}`));
      row.append(summary,el("p","",`${money(g.budget)} TOKENS`),el("span","status "+g.status,statusLabel(g.status)));
      const actions=el("div","row-actions");
      if(g.assignedFreelancerId){const b=el("button","","BOARD");b.onclick=()=>openBoard(g.gigId);actions.append(b)}
      row.append(actions);p.append(row);
    });
    content.append(p);
  });
  content.append(myRating());
}
/* How freelancers rated this client. */
function myRating(){
  const s=section("What freelancers say about you","Loading…");
  if(!me){s.querySelector(".feed-count").textContent="";return s}
  api(`/api/clients/${me.userId}/profile`).then(c=>{
    s.querySelector(".feed-count").textContent=clientRatingText(c);
    if(c.reviews.length)c.reviews.forEach(r=>s.append(clientReviewItem(r)));
    else s.append(el("p","feed-count","Freelancers can rate you after you approve their work. Ratings show on your gigs."));
  }).catch(e=>{s.querySelector(".feed-count").textContent=e.message});
  return s;
}
function payments(){title.textContent="Payments.";content.replaceChildren();content.append(buyTokensPanel());renderPayments(content,gigs,{role:"client",onPay:payFreelancer})}

/* ---------- Buy tokens: pay off-platform, an admin credits the wallet after checking ---------- */
const REQUEST_LABEL={PENDING:"Waiting for admin",APPROVED:"Added to wallet",REJECTED:"Not approved"};
function buyTokensPanel(){
  const box=el("section","buy-tokens");box.id="buy-tokens";
  const left=el("div");const right=el("div");box.append(left,right);
  left.append(el("p","board-kicker","WALLET"),el("h2","","Buy tokens"),el("div","buy-tokens-balance",`${money(me?.tokenBalance)} tokens`));
  const help=el("p","board-hint","Loading payment details…");left.append(help);
  const form=el("form","modal-form post-form");
  const amount=Object.assign(el("input"),{type:"number",min:"1",step:"1",required:true,placeholder:"e.g. 500"});
  const method=el("select");
  const reference=Object.assign(el("input"),{maxLength:80,required:true,placeholder:"Transaction ID or receipt number"});
  const note=Object.assign(el("textarea"),{maxLength:300,placeholder:"Anything the admin should know (optional)"});note.style.minHeight="70px";
  const field=(label,input,hint)=>{const l=el("label","",label);l.append(input);if(hint)l.append(el("small","field-hint",hint));form.append(l)};
  field("Tokens to buy",amount);field("How you paid",method);field("Payment reference",reference,"From your bank / JazzCash / Easypaisa receipt, so the admin can find your payment.");field("Note",note);
  const error=el("p","form-error");error.setAttribute("role","alert");
  const submit=el("button","primary","Send request");submit.type="submit";
  form.append(error,submit);left.append(form);
  right.append(el("h3","tx-section-title","Your requests"));
  const list=el("ul","tx-list");right.append(list);
  async function refresh(){
    let data;
    try{data=await api("/api/client/token-purchase")}catch(e){help.textContent=e.message;return}
    help.textContent=data.info.instructions;
    if(!method.options.length){method.append(...data.info.methods.map(m=>{const o=el("option","",m);o.value=m;return o}));amount.max=String(data.info.maxAmount)}
    list.replaceChildren();
    if(!data.requests.length)list.append(Object.assign(el("li"),{textContent:"No requests yet."}));
    data.requests.forEach(r=>{
      const li=el("li");
      li.append(el("span","",`${money(r.amount)} tokens · ${r.paymentMethod}`),el("span",`request-status ${r.status}`,REQUEST_LABEL[r.status]||r.status),
        el("small","",`Ref ${r.paymentReference} · sent ${String(r.createdAt||"").slice(0,10)}${r.adminNote?` · admin: ${r.adminNote}`:""}`));
      list.append(li);
    });
  }
  form.onsubmit=async e=>{
    e.preventDefault();error.textContent="";
    const n=Number(amount.value);
    if(!Number.isInteger(n)||n<1){error.textContent="Enter a whole number of tokens.";return}
    if(reference.value.trim().length<3){error.textContent="Enter the payment reference from your receipt.";return}
    if(!await confirmAction(`Request ${money(n)} tokens?`,`An admin will check your ${method.value} payment (ref ${reference.value.trim()}) and then add ${money(n)} tokens to your wallet. Only send this after you've paid.`,"Send request"))return;
    submit.disabled=true;
    try{await api("/api/client/token-requests",{method:"POST",body:JSON.stringify({amount:n,paymentMethod:method.value,paymentReference:reference.value.trim(),note:note.value.trim()})});toast("Request sent. An admin will confirm your payment");form.reset();await refresh()}
    catch(err){error.textContent=err.message}
    finally{submit.disabled=false}
  };
  refresh();
  return box;
}
function disputesView(){title.textContent="Disputes.";content.replaceChildren();renderDisputes(content)}
function messagesView(){
  title.textContent="Messages.";content.replaceChildren();
  const startWith=chatTarget;chatTarget=null;
  renderMessages(content,{startWith,onRead:()=>chatBadge.refresh()});
}

/* ---------- Navigation ---------- */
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
const clientViews={home:renderHome,gigs:renderGigs,post:postGig,review:review,submitted:submitted,ledger:activity,payments:payments,disputes:disputesView,messages:messagesView};
const postGigButton=document.querySelector("#post-gig");
function selectView(view){
  const b=viewButtons.find(x=>x.dataset.view===view)||viewButtons[0];
  viewButtons.forEach(x=>x.classList.toggle("active",x===b));
  moveViewSlider(b);
  // Already on the Post a gig form, so the shortcut button is redundant there.
  postGigButton.style.display=b.dataset.view==="post"?"none":"";
  clientViews[b.dataset.view]();
}
viewButtons.forEach(b=>b.onclick=()=>selectView(b.dataset.view));
moveViewSlider(viewButtons.find(button=>button.classList.contains("active")));
postGigButton.onclick=()=>selectView("post");
// The wallet chip in the header opens Payments, where tokens can be bought.
const walletChip=document.querySelector(".wallet-chip");
if(walletChip){walletChip.tabIndex=0;walletChip.setAttribute("role","button");walletChip.title="Buy tokens";walletChip.style.cursor="pointer";
  walletChip.onclick=()=>selectView("payments");walletChip.onkeydown=e=>{if(e.key==="Enter"||e.key===" "){e.preventDefault();selectView("payments")}}}
document.querySelector("#logout").onclick=async()=>{await api("/api/logout",{method:"POST"});location.assign("/")};
mountNotifications(async n=>{
  const target={NEW_APPLICATION:"review",HIRE_ACCEPTED:"submitted",HIRE_DECLINED:"home",WORK_SUBMITTED:"submitted",BOARD_CARD:"submitted",
    DISPUTE_OPENED:"disputes",DISPUTE_RESOLVED:"disputes",DISPUTE_ESCALATED:"disputes",NEW_CLIENT_REVIEW:"ledger",GIG_REMOVED:"gigs",PAYMENT_UPDATED:"payments",
    TOKENS_APPROVED:"payments",TOKENS_REJECTED:"payments",WALLET_ADJUSTED:"payments"}[n.type]||"gigs";
  await load(target);
  if(n.type==="BOARD_CARD"&&n.gigId)openBoard(n.gigId);
});
window.addEventListener("resize",()=>moveViewSlider(viewButtons.find(b=>b.classList.contains("active"))));
load("home");

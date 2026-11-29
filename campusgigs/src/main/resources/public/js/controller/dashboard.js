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

import { api } from "../model/api.js";
import { el, toast, timeAgo, avatar } from "./dashboard.js";

const ROLE_LABEL={CLIENT:"Client",FREELANCER:"Freelancer",ADMINISTRATOR:"Admin"};
const POLL_MS=4000;

/** Adds an unread-count badge to a nav button and keeps it current. */
export function mountChatBadge(button){
  if(!button)return {refresh(){}};
  const badge=el("span","nav-badge","");badge.hidden=true;badge.setAttribute("aria-label","unread messages");
  button.append(badge);
  async function refresh(){
    // Only show a badge when there is something unread; never a "0".
    try{const {unread}=await api("/api/messages/unread");const n=Number(unread)||0;badge.hidden=n<=0;badge.textContent=n>0?(n>9?"9+":String(n)):"";button.setAttribute("aria-label",n>0?`Messages, ${n} unread`:"Messages")}catch(e){/* signed out */}
  }
  refresh();setInterval(refresh,20000);
  return {refresh};
}

function timeOf(value){return new Date(value).toLocaleTimeString([],{hour:"2-digit",minute:"2-digit"})}
function dayOf(value){
  const d=new Date(value);const today=new Date();const y=new Date();y.setDate(today.getDate()-1);
  if(d.toDateString()===today.toDateString())return "Today";
  if(d.toDateString()===y.toDateString())return "Yesterday";
  return d.toLocaleDateString(undefined,{weekday:"short",day:"numeric",month:"short",year:"numeric"});
}

/**
 * Renders the Messages screen into container.
 * startWith: optional {userId, fullName, role} to open a conversation with straight away.
 * onRead: called after messages are marked read (to refresh nav badges).
 */
export function renderMessages(container,{startWith,onRead}={}){
  const root=el("div","chat");
  const side=el("aside","chat-side");
  const sideHead=el("div","chat-side-head");sideHead.append(el("h2","","Chats"));
  const newChat=el("button","small-button","New chat");newChat.type="button";newChat.onclick=pickContact;
  sideHead.append(newChat);
  const list=el("div","chat-list");
  side.append(sideHead,list);
  const main=el("section","chat-main");
  root.append(side,main);container.append(root);

  let conversations=[];let pending=startWith||null;let active=null;let lastSignature="";
  let log=null;let composer=null;

  function alive(){return root.isConnected}
  function showEmpty(){
    root.classList.remove("has-thread");active=null;
    main.replaceChildren(el("div","chat-empty","Pick a conversation, or press New chat to message someone you've worked with or an admin."));
  }

  async function loadList(){
    try{conversations=await api("/api/messages/conversations")}catch(e){list.replaceChildren(el("p","chat-hint",e.message));return}
    paintList();
  }
  function paintList(){
    const items=[...conversations];
    if(pending&&!items.some(c=>c.userId===pending.userId))items.unshift({...pending,active:true,lastMessage:"New conversation",unread:0});
    list.replaceChildren();
    if(!items.length){list.append(el("p","chat-hint","No conversations yet."));return}
    items.forEach(c=>{
      const b=el("button","chat-item"+(c.userId===active?" active":"")+(c.unread?" unread":""));b.type="button";
      b.append(avatar(c.userId,c.fullName));
      const text=el("span","chat-item-text");
      const top=el("span","chat-item-top");top.append(el("strong","",c.fullName),el("small","",c.lastAt?timeAgo(c.lastAt):""));
      text.append(top,el("span","chat-item-role",(ROLE_LABEL[c.role]||c.role)+(c.active===false?" · inactive":"")),
        el("span","chat-item-last",(c.lastFromMe?"You: ":"")+(c.lastMessage||"")));
      b.append(text);
      if(c.unread)b.append(el("span","chat-unread",String(c.unread)));
      b.onclick=()=>open(c.userId);
      list.append(b);
    });
  }

  async function open(userId){
    active=userId;lastSignature="";root.classList.add("has-thread");paintList();
    main.replaceChildren(el("div","chat-empty","Loading conversation…"));
    let thread;
    try{thread=await api(`/api/messages/with/${userId}`)}catch(e){main.replaceChildren(el("div","chat-empty",e.message));return}
    if(active!==userId)return;
    if(pending&&pending.userId===userId)pending={userId,fullName:thread.with.fullName,role:thread.with.role};
    const head=el("header","chat-head");
    const back=el("button","small-button chat-back","←");back.type="button";back.setAttribute("aria-label","Back to chats");back.onclick=showEmpty;
    const who=el("div");who.append(el("h3","",thread.with.fullName),el("p","",ROLE_LABEL[thread.with.role]||thread.with.role));
    head.append(back,avatar(thread.with.userId,thread.with.fullName),who);
    log=el("div","chat-log");log.setAttribute("aria-live","polite");
    composer=el("form","chat-compose");
    const input=el("textarea");input.rows=1;input.maxLength=2000;input.setAttribute("aria-label",`Message ${thread.with.fullName}`);
    input.placeholder=thread.canReply?`Message ${thread.with.fullName.split(" ")[0]}…  (Enter to send, Shift+Enter for a new line)`:"This account is no longer active";
    input.disabled=!thread.canReply;
    const send=el("button","feed-action","Send");send.type="submit";send.disabled=!thread.canReply;
    composer.append(input,send);
    input.onkeydown=e=>{if(e.key==="Enter"&&!e.shiftKey){e.preventDefault();composer.requestSubmit()}};
    composer.onsubmit=async e=>{
      e.preventDefault();const body=input.value.trim();if(!body)return;
      send.disabled=true;
      try{await api(`/api/messages/with/${userId}`,{method:"POST",body:JSON.stringify({body})});input.value="";pending=null;await refreshThread(true);loadList()}
      catch(err){toast(err.message)}
      finally{send.disabled=!thread.canReply;input.focus()}
    };
    main.replaceChildren(head,log,composer);
    paintLog(thread.messages,thread.with.userId,true);
    input.focus();
    onRead?.();loadList();
  }

  function paintLog(messages,otherId,forceScroll){
    const signature=messages.length+":"+(messages.at(-1)?.messageId||0);
    if(signature===lastSignature)return;
    lastSignature=signature;
    const nearBottom=log.scrollHeight-log.scrollTop-log.clientHeight<80;
    log.replaceChildren();
    if(!messages.length)log.append(el("p","chat-hint","No messages yet. Say hello!"));
    let day="";
    messages.forEach(m=>{
      const d=dayOf(m.createdAt);if(d!==day){day=d;log.append(el("span","chat-day",d))}
      const bubble=el("div","chat-bubble"+(m.senderId===otherId?"":" mine"));
      bubble.append(document.createTextNode(m.body),el("time","",timeOf(m.createdAt)));
      log.append(bubble);
    });
    if(forceScroll||nearBottom)log.scrollTop=log.scrollHeight;
  }

  async function refreshThread(forceScroll){
    if(!active||!log)return;
    const userId=active;
    try{const thread=await api(`/api/messages/with/${userId}`);if(active===userId)paintLog(thread.messages,thread.with.userId,forceScroll)}catch(e){/* keep last view */}
  }

  async function pickContact(){
    let contacts;
    try{contacts=await api("/api/messages/contacts")}catch(e){toast(e.message);return}
    const backdrop=el("div","modal-backdrop open");const modal=el("section","modal");
    modal.append(el("p","","NEW CHAT"),el("h2","","Who do you want to message?"));
    const search=el("input","contact-search");search.type="search";search.placeholder="Search by name";search.setAttribute("aria-label","Search contacts");
    const box=el("div","contact-list");
    const paint=()=>{
      const q=search.value.trim().toLowerCase();box.replaceChildren();
      const found=contacts.filter(c=>c.fullName.toLowerCase().includes(q));
      if(!found.length)box.append(el("p","chat-hint",contacts.length?"Nobody matches that name.":"No contacts yet. You can message an admin, or people you've hired / applied to."));
      found.forEach(c=>{
        const b=el("button","chat-item");b.type="button";
        b.append(avatar(c.userId,c.fullName));
        const t=el("span","chat-item-text");t.append(el("strong","",c.fullName),el("span","chat-item-role",ROLE_LABEL[c.role]||c.role));b.append(t);
        b.onclick=()=>{close();pending={userId:c.userId,fullName:c.fullName,role:c.role};open(c.userId)};
        box.append(b);
      });
    };
    search.oninput=paint;paint();
    const actions=el("div","modal-actions");const cancel=el("button","","Cancel");cancel.type="button";actions.append(cancel);
    modal.append(search,box,actions);backdrop.append(modal);document.body.append(backdrop);search.focus();
    const onKey=e=>{if(e.key==="Escape")close()};document.addEventListener("keydown",onKey);
    function close(){document.removeEventListener("keydown",onKey);backdrop.remove()}
    cancel.onclick=close;backdrop.onclick=e=>{if(e.target===backdrop)close()};
  }

  const timer=setInterval(()=>{
    if(!alive()){clearInterval(timer);return}
    loadList();refreshThread(false);
  },POLL_MS);

  showEmpty();
  loadList().then(()=>{if(startWith)open(startWith.userId)});
}

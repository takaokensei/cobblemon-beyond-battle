// Native light dismissal keeps popups inside the dialog's focus scope.
export function surface(trigger, popup, signal) {
  const listen = (el,name,fn,opts={})=>el.addEventListener(name,fn,{signal,...opts});
  const items = () => [...popup.querySelectorAll('button:not([hidden])')];
  const open = () => popup.matches(':popover-open');
  function place() {
    if (!open()) return;
    const r = trigger.getBoundingClientRect();
    const visibleHeight=Math.min(innerHeight,window.visualViewport?.height||innerHeight);
    const sheet = popup.role==='listbox' && innerWidth<540;
    const above = r.top-16, below = visibleHeight-r.bottom-16;
    const up = sheet || above >= popup.scrollHeight || above > below;
    popup.style.maxHeight = (sheet ? visibleHeight*.38 : Math.max(44,up?above:below))+'px';
    const x = Math.max(8,Math.min(innerWidth-popup.offsetWidth-8,
      sheet ? (innerWidth-popup.offsetWidth)/2 : popup.role==='listbox'?r.left:r.right-popup.offsetWidth));
    popup.style.left=x+'px';
    popup.style.top=(sheet?visibleHeight-popup.offsetHeight-8:up?r.top-popup.offsetHeight-8:r.bottom+8)+'px';
    popup.style.transformOrigin=(sheet?'center':(r.left+r.width/2-x)+'px')+(up?' bottom':' top');
  }
  listen(popup,'toggle',()=>{
    trigger.ariaExpanded=String(open());
    if (!open()) return;
    place();
    // The native toggle event may arrive after keyboard focus has already moved.
    if(!popup.contains(document.activeElement))
      (popup.querySelector('[aria-selected=true]') || items()[0])?.focus({preventScroll:true});
    popup.querySelector(':focus')?.scrollIntoView({block:'nearest'});
  });
  listen(window,'resize',place);
  if(window.visualViewport)listen(window.visualViewport,'resize',place);
  listen(document,'scroll',place,{capture:true,passive:true});
  listen(popup,'click',e=>{
    if (!e.target.closest('button')) return;
    popup.hidePopover();
    if (trigger.getClientRects().length) trigger.focus({preventScroll:true});
  });
  listen(document,'focusin',e=>{
    if (open() && !popup.contains(e.target) && e.target!==trigger) popup.hidePopover();
  });
  listen(trigger,'keydown',e=>{
    if (['ArrowDown','ArrowUp'].includes(e.key)) {
      e.preventDefault();
      if(!open()) popup.showPopover({source:trigger});
    }
  });
  let prefix='', last=0;
  listen(popup,'keydown',e=>{
    const list=items(), i=list.indexOf(document.activeElement);
    const keys={Home:0,End:list.length-1,ArrowDown:(i+1)%list.length,ArrowUp:(i+list.length-1)%list.length};
    if (e.key==='Escape') {
      e.preventDefault();
      popup.hidePopover();
      trigger.focus();
    } else if (Object.hasOwn(keys,e.key)) {
      e.preventDefault();
      list[keys[e.key]].focus();
    } else if (e.key.length===1 && e.key!==' ' && !e.altKey && !e.ctrlKey && !e.metaKey) {
      prefix=(e.timeStamp-last<600?prefix:'')+e.key.toLowerCase();
      last=e.timeStamp;
      list.find(el=>el.textContent.trim().toLowerCase().startsWith(prefix))?.focus();
    }
  });
  signal?.addEventListener('abort',()=>{if(open()) popup.hidePopover()});
}

export function picker(dialog, clips, initial, labels, phases, pt, signal, change) {
  const trigger=dialog.querySelector('[data-pick]');
  const popup=dialog.querySelector('[role=listbox]');
  const single=dialog.querySelector('[data-single]');
  const title=clips.length===1?single:trigger;
  single.hidden=title!==single;
  trigger.hidden=title!==trigger;
  popup.replaceChildren();
  const groups=new Map();
  const options=new Map();
  function select(name) {
    for (const [key,item] of options) item.ariaSelected=String(key===name);
    title.textContent=labels[name]?.[0] || phases[name] || name;
    const type=dialog.querySelector('[data-element]');
    type.hidden=!labels[name];
    if(labels[name]){
      type.className='type type-'+labels[name][1].toLowerCase();
      type.textContent=labels[name][2];
    }
    change(name);
  }
  if(clips.length>1) {
    surface(trigger,popup,signal);
    for(const {name} of clips) {
      const category=labels[name]?0:/^(hold|release)/.test(name)?1:name==='habit'?2:3;
      if(!groups.has(category)){
        const group=document.createElement('div');
        group.role='group';
        const heading=document.createElement('div');
        heading.className='category';
        heading.textContent=(pt?['Golpes','Carga','Hábitos','Viagem']:['Attacks','Charging','Habits','Travel'])[category];
        group.ariaLabel=heading.textContent;
        heading.ariaHidden='true';
        group.append(heading);
        groups.set(category,group);
      }
      const button=document.createElement('button');
      button.role='option';
      button.tabIndex=-1;
      button.dataset.track=name;
      const icon=document.createElementNS('http://www.w3.org/2000/svg','svg');
      icon.setAttribute('viewBox','0 0 24 24');
      icon.setAttribute('aria-hidden','true');
      const path=document.createElementNS(icon.namespaceURI,'path');
      path.setAttribute('d',[
        'M14 2 4 14h7l-1 8 10-12h-7z',
        'M9 4a9 9 0 1 0 6 0M12 2v10',
        'M12 20C-6 9 6 0 12 7c6-7 18 2 0 13Z',
        'm3 11 18-8-8 18-2-8zM11 13 21 3'
      ][category]);
      icon.append(path);
      button.textContent=labels[name]?.[0] || phases[name] || name;
      button.prepend(icon);
      button.addEventListener('click',()=>select(name),{signal});
      groups.get(category).append(button);
      options.set(name,button);
    }
    for(const key of [...groups.keys()].sort()) popup.append(groups.get(key));
  }
  select(initial);
}

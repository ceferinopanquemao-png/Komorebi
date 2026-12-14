let values={};
export const preferences={
 async load(){if(globalThis.komorebiPlatform?.preferences)values=await globalThis.komorebiPlatform.preferences.load();else if(globalThis.browser?.storage)values=await browser.storage.local.get(['paper','auto-lock']);else{try{values=JSON.parse(localStorage.getItem('komorebi-preferences')||'{}');}catch{values={};}}},
 get(key){return values[key]??null;},
 set(key,value){values[key]=value;if(globalThis.komorebiPlatform?.preferences)Promise.resolve(globalThis.komorebiPlatform.preferences.set(key,value)).catch(()=>{});else if(globalThis.browser?.storage)browser.storage.local.set({[key]:value}).catch(()=>{});else localStorage.setItem('komorebi-preferences',JSON.stringify(values));}
};

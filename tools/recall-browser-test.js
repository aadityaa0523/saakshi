try {
  let assertions=0;
  const ensure=(ok,msg)=>{if(!ok)throw new Error(msg);assertions++};
  const click=(sel,container=document)=>{const b=container.querySelector(sel);ensure(!!b,sel);b.click()};
  const reply=id=>click('[data-reply="'+id+'"]');
  const answer=i=>$('responses').children[i].click();
  const testScore=score=>ensure($('checkTitle').textContent.startsWith(score+' / 3'),$('checkTitle').textContent);
  const setLanguage=(role,lang)=>click('#'+role+' .languages button[lang="'+lang+'"]');
  function fit(container) {
    ensure(document.body.scrollWidth<=window.innerWidth+1,'body too wide '+document.body.scrollWidth);
    for(const e of container.querySelectorAll('button, h2, p, .languages, footer')){
      if(e.getClientRects().length===0)continue;
      const r=e.getBoundingClientRect();
      ensure(r.left>=-1&&r.right<=innerWidth+1 && e.scrollWidth<=e.clientWidth+2,'overflow '+e.outerHTML.slice(0,100)+' '+e.clientWidth+'/'+e.scrollWidth);
      if(e.tagName==='BUTTON')ensure(r.height>=47&&r.width>=47,'small '+e.textContent+' '+r.height+'/'+r.width);
    }
  }
  const lang=['en','hi','te'];
  let screens=0,roads=0,quizzes=0;
  for(const a of lang)for(const b of lang){
    $('reset').click();
    setLanguage('helper',a);setLanguage('witness',b);
    const actions=[[],['DECLINE'],['ACCEPT'],['ACCEPT','CLAIM_CONTACT'],['ACCEPT','NO_ANSWER'],['ACCEPT','LOST_TOUCH'],['ACCEPT','CLAIM_CONTACT','CONFIRM_CONTACT']];
    const expected=['none','none','offer','offer','failed','none','reached'];
    for(let i=0;i<actions.length;i++){
      $('reset').click();
      for(const cmd of actions[i])reply(cmd);
      ensure(status===expected[i],'wrong call result');
      fit(document.querySelector('main'));screens++;
      if(i===3){
        $('flip').click();fit(document.querySelector('main'));$('flip').click();
        reply('LOST_TOUCH');reply('ASK_ANOTHER');
        ensure(status==='none','left leaked contact');
      }
      if(i===4){
        reply('ASK_ANOTHER');reply('DECLINE');
        ensure(status==='failed','earlier failed attempt lost');
        reply('ASK_ANOTHER');reply('ACCEPT');ensure(status==='offer','new claimant');
      }
      if(i===6){
        reply('CORRECT');ensure(status==='offer','claim not revoked');
      }
    }
    $('reset').click();
    for(let i=0;i<3;i++)for(let j=0;j<3;j++){
      $('level').click();$('choices').children[i].click();
      ensure(step==='pass'&&level==='UNKNOWN','first choice leaked');
      $('choices').children[0].click();$('choices').children[j].click();
      const expected=[['ON','CONFLICT','UNKNOWN'],['CONFLICT','BELOW','UNKNOWN'],['UNKNOWN','UNKNOWN','UNKNOWN']][i][j];
      ensure(level===expected,'wrong road');roads++;
      fit($('crossing'));$('levelBack').click();
      $('show').click();fit($('report'));
      ensure($('summary').textContent===pack.reports[b].none[level].text,'wrong report');
      $('close').click();
      $('reset').click();
    }
    $('level').click();$('choices').children[0].click();$('levelBack').click();
    ensure(level==='UNKNOWN','abandoned road guessed');$('reset').click();
  }
  for (const l of lang)for(const state of ['none','offer','failed','reached'])for(const road of ['UNCHECKED','UNKNOWN','CONFLICT','ON','BELOW']){
    status=state;level=road;languages.witness=l;render();
    $('recall').click();fit(exam);answer(0);
    const truth=[state==='reached'?2:state==='failed'?1:0,road==='ON'?1:road==='BELOW'?2:0,1];
    for(const i of truth){fit(exam);answer(i)}
    testScore(3);fit(exam);
    ensure($('reasons').querySelectorAll('.right').length===3,'right answers');
    answer(1);truth.forEach(i=>answer((i+1)%3));testScore(0);fit(exam);
    ensure($('reasons').querySelectorAll('.wrong').length===3,'misses');
    answer(0);ensure($('report').open&&$('summary').textContent===pack.reports[l][state][road].text,'wrong result QR');
    $('close').click();quizzes+=2;
  }
  $('reset').click();setLanguage('witness','en');$('recall').click();answer(1);answer(0);answer(1);
  $('readLang').children[2].click();answer(0);$('readLang').children[1].click();answer(1);
  testScore(3);ensure(exam.lang==='hi'&&level==='UNCHECKED'&&status==='none','example edited current handoff');
  $('leaveCheck').click();$('reset').click();
  ensure(!exam.open&&!$('crossing').open&&!$('report').open,'modal open');
  document.title='PASS '+JSON.stringify({assertions,screens,roads,quizzes,width:innerWidth,height:innerHeight});
} catch(e) {document.title='FAIL '+e.message+' '+String(e.stack||'').slice(0,200)}

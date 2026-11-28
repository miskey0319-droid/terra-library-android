
(function(){
  if (window.__terraUI) { try{window.__terraUI.refresh()}catch(e){}; return; }

  function el(tag, cls, html){
    var e=document.createElement(tag);
    if(cls) e.className=cls;
    if(html!=null) e.innerHTML=html;
    return e;
  }
  var BURGER = '<svg viewBox="0 0 24 24" width="21" height="21" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round"><path d="M4 6h16M4 12h16M4 18h16"/></svg>';
  var TEXT_ICON = '<svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"><path d="M4 6h16M4 12h10M4 18h13"/></svg>';
  var TG_ICON = '<svg viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><path d="M21.94 4.3 18.6 20.1c-.25 1.12-.92 1.4-1.86.87l-5.14-3.79-2.48 2.39c-.28.28-.5.5-1.03.5l.37-5.24 9.55-8.63c.42-.37-.09-.58-.64-.21L5.55 12.9.47 11.3c-1.1-.34-1.12-1.1.23-1.63L20.5 2.6c.92-.34 1.72.21 1.44 1.7z"/></svg>';
  var INFO_ICON = '<svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round"><circle cx="12" cy="12" r="9"/><path d="M12 11v5"/><circle cx="12" cy="7.6" r=".9" fill="currentColor" stroke="none"/></svg>';
  var PICT_ICON = '<svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"><rect x="3" y="5" width="18" height="14" rx="2"/><path d="M3 15l4-3 4 3 3-2 4 3"/><circle cx="8.5" cy="9.5" r="1.2"/></svg>';

  function syncBarColor(){
    try{
      var bg = getComputedStyle(document.body).backgroundColor;
      if(!bg || bg==='rgba(0, 0, 0, 0)') bg = getComputedStyle(document.documentElement).backgroundColor;
      document.documentElement.style.setProperty('--terra-bar-color', bg);
    }catch(e){}
  }

  function build(){
    var top = document.querySelector('.topbar');
    var rail = document.querySelector('.rail');
    var controls = document.querySelector('.reading-controls');
    if(!top || !rail || !controls) return;

    // 遮罩
    if(!document.querySelector('.terra-scrim')){
      var sc = el('div','terra-scrim');
      sc.addEventListener('click', function(){
        document.body.classList.remove('terra-drawer-open');
      });
      document.body.appendChild(sc);
    }

    // 汉堡
    if(!top.querySelector('.terra-burger')){
      var b = el('button','terra-burger',BURGER);
      b.setAttribute('aria-label','菜单');
      b.addEventListener('click', function(ev){
        ev.stopPropagation();
        document.body.classList.toggle('terra-drawer-open');
      });
      top.insertBefore(b, top.firstChild);
    }

    // 纯文本 / 剧场 切换
    if(!controls.querySelector('.terra-mode-btn')){
      var m = el('button','terra-mode-btn');
      m.addEventListener('click', function(ev){
        ev.stopPropagation();
        var on = document.body.classList.toggle('terra-text');
        try{ localStorage.setItem('terra-text-only', on?'1':'0'); }catch(e){}
        paint(m, on);
        // 站点自己的图片舞台开关也同步一下
        if(!on){
          var gb = document.querySelector('.chapter-gallery-button');
          if(gb && gb.getAttribute('aria-pressed')==='false'){}
        }
      });
      controls.insertBefore(m, controls.firstChild);
      var saved = '0';
      try{ saved = localStorage.getItem('terra-text-only')||'0'; }catch(e){}
      var initOn = saved==='1';
      if(initOn) document.body.classList.add('terra-text');
      paint(m, initOn);
    }

    // 抽屉头部
    if(!rail.querySelector('.terra-drawer-head')){
      var head = el('div','terra-drawer-head');
      head.innerHTML = '<span>泰拉文库 · 目录</span><button class="terra-drawer-close" aria-label="关闭">✕</button>';
      head.querySelector('button').addEventListener('click', function(ev){
        ev.stopPropagation();
        document.body.classList.remove('terra-drawer-open');
      });
      rail.insertBefore(head, rail.firstChild);
    }

    // 关于
    if(!rail.querySelector('.terra-about-btn')){
      var ab = el('button','terra-about-btn');
      ab.innerHTML = INFO_ICON + '<span>关于</span>';
      ab.addEventListener('click', function(ev){
        ev.stopPropagation();
        document.body.classList.remove('terra-drawer-open');
        openAbout();
      });
      var ed = rail.querySelector('.rail-edition');
      if (ed) rail.insertBefore(ab, ed); else rail.appendChild(ab);
      var div = el('div','rail-divider');
      rail.insertBefore(div, ab);
    }

    // 抽屉里点按钮后自动关闭
    rail.addEventListener('click', function(ev){
      var t = ev.target.closest('button');
      if(t) setTimeout(function(){ document.body.classList.remove('terra-drawer-open'); }, 120);
    });

    // 把各面板里的大号「泰拉文库」压成小字
    var all = document.querySelectorAll('h1,h2,h3,strong,span,div,p,a');
    for (var i=0;i<all.length;i++){
      var e = all[i];
      if (e.children.length<=2 && e.textContent && e.textContent.trim()==='泰拉文库'){
        if (!e.classList.contains('terra-brand-small')) e.classList.add('terra-brand-small');
        try{
          if (!e.dataset.terraSmall){
            e.dataset.terraSmall='1';
            e.style.setProperty('font-size','14px','important');
            e.style.setProperty('line-height','1.3','important');
            e.style.setProperty('font-weight','600','important');
            e.style.setProperty('letter-spacing','.05em','important');
            e.style.setProperty('opacity','.68','important');
          }
        }catch(err){}
      }
    }

    // target=_blank 在 WebView 里会被吞掉，改成同窗口导航交给原生外跳
    if (!window.__terraBlankFix) {
      window.__terraBlankFix = 1;
      document.addEventListener('click', function(e){
        var a = e.target && e.target.closest ? e.target.closest('a[target="_blank"]') : null;
        if (a && a.href) {
          e.preventDefault();
          e.stopPropagation();
          location.href = a.href;
        }
      }, true);
    }

    syncBarColor();
  }

  function openAbout(){
    var m = document.querySelector('.terra-about-mask');
    if (!m) {
      m = el('div','terra-about-mask');
      m.innerHTML =
        '<div class="terra-about-card">' +
          '<div class="terra-about-head"><h3>关于</h3>' +
            '<button class="terra-about-close" aria-label="关闭">✕</button></div>' +
          '<div class="terra-about-body">' +
            '<div class="terra-about-row"><b>泰拉文库 · 离线版</b><br>版本 1.2.4　包名 com.miskey.terra</div>' +
            '<div class="terra-about-sep"></div>' +
            '<div class="terra-about-row">本站封装 · 离线打包<br><b>小满 &amp; miskey0319</b></div>' +
            '<div class="terra-about-row">' +
              '<div class="terra-tg">' + TG_ICON +
                '<span class="terra-tg-label">频道</span>' +
                '<a href="https://t.me/miskey319">t.me/miskey319</a></div>' +
              '<div class="terra-tg">' + TG_ICON +
                '<span class="terra-tg-label">个人</span>' +
                '<a href="https://t.me/miskey0319">@miskey0319</a></div>' +
            '</div>' +
            '<div class="terra-about-row">原站作者 · 原文件提供<br><b>bili_45520585709</b><span class="terra-about-tag">B站 UID 1789286578</span><br>' +
              '<a href="https://terra-library.pages.dev">terra-library.pages.dev</a></div>' +
            '<div class="terra-about-sep"></div>' +
            '<div class="terra-about-row">剧情数据来源<br>' +
              'ArknightsAssets / ArknightsGamedata<br>ArknightsAssets2（立绘与音频）<br>' +
              'Kengxxiao / akgcc-arkdata / AECDICT / PRTS Wiki</div>' +
            '<div class="terra-about-note">剧情文本、立绘、音频版权归 鹰角网络（Hypergryph）所有。' +
              '本应用仅为个人离线阅读，不含商业用途，不售卖、不分发素材。</div>' +
          '</div>' +
        '</div>';
      document.body.appendChild(m);
      m.addEventListener('click', function(ev){
        if (ev.target === m) m.classList.remove('on');
      });
      m.querySelector('.terra-about-close').addEventListener('click', function(){
        m.classList.remove('on');
      });
    }
    requestAnimationFrame(function(){ m.classList.add('on'); });
  }

  function paint(btn, on){
    btn.classList.toggle('on', !on);
    btn.innerHTML = (on? TEXT_ICON : PICT_ICON) + '<span>' + (on? '纯文本' : '剧场图文') + '</span>';
  }

  var timer = null;
  function refresh(){
    clearTimeout(timer);
    timer = setTimeout(function(){ try{ build(); }catch(e){ try{window.TerraLog.log('ui-err '+e)}catch(x){} } }, 80);
  }

  window.__terraUI = { refresh: refresh, build: build };

  window.addEventListener('load', refresh);
  refresh();
  new MutationObserver(refresh).observe(document.body, {childList:true, subtree:false});
  setTimeout(refresh, 400);
  setTimeout(refresh, 1200);
  setTimeout(syncBarColor, 1600);
})();


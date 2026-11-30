/* Small helpers. No inline scripts are used (the Content Security Policy blocks them). */
(function () {
  // dark mode toggle
  try { var t = localStorage.getItem('theme'); if (t) document.documentElement.setAttribute('data-theme', t); } catch (e) {}
  document.addEventListener('click', function (e) {
    var b = e.target.closest('[data-theme-toggle]');
    if (!b) return;
    var h = document.documentElement, dark = h.getAttribute('data-theme') === 'dark' ||
      (!h.getAttribute('data-theme') && window.matchMedia('(prefers-color-scheme: dark)').matches);
    h.setAttribute('data-theme', dark ? 'light' : 'dark');
    try { localStorage.setItem('theme', dark ? 'light' : 'dark'); } catch (x) {}
  });
  // confirm before dangerous forms: <form data-confirm="Are you sure?">
  document.addEventListener('submit', function (e) {
    var m = e.target.getAttribute && e.target.getAttribute('data-confirm');
    if (m && !window.confirm(m)) e.preventDefault();
  });
  // rich text editor for <textarea data-rte>
  function cmd(c, v) { document.execCommand(c, false, v || null); }
  document.querySelectorAll('textarea[data-rte]').forEach(function (ta) {
    var bar = document.createElement('div'); bar.className = 'rtb';
    var ed = document.createElement('div'); ed.className = 'rte'; ed.contentEditable = 'true'; ed.innerHTML = ta.value;
    var tools = [['Bold', 'bold'], ['Italic', 'italic'], ['Underline', 'underline'], ['Subheading', 'formatBlock', 'H4'], ['Paragraph', 'formatBlock', 'P'],
      ['Bullets', 'insertUnorderedList'], ['Numbers', 'insertOrderedList'], ['Link', 'link'], ['Table', 'table'], ['Clear', 'removeFormat']];
    tools.forEach(function (t) {
      var b = document.createElement('button'); b.type = 'button'; b.textContent = t[0];
      b.addEventListener('mousedown', function (ev) { ev.preventDefault(); });
      b.addEventListener('click', function () {
        ed.focus();
        if (t[1] === 'link') { var u = window.prompt('Link address (https://...)'); if (u && /^https?:\/\//i.test(u)) cmd('createLink', u); }
        else if (t[1] === 'table') cmd('insertHTML', '<table><tr><th>Heading</th><th>Heading</th></tr><tr><td>&nbsp;</td><td>&nbsp;</td></tr><tr><td>&nbsp;</td><td>&nbsp;</td></tr></table><p></p>');
        else cmd(t[1], t[2]);
      });
      bar.appendChild(b);
    });
    ta.style.display = 'none';
    ta.parentNode.insertBefore(bar, ta); ta.parentNode.insertBefore(ed, ta);
    ta.form.addEventListener('submit', function () { ta.value = ed.innerHTML; });
  });
})();

(function () {
  var sheet = document.getElementById('moreSheet');
  if (!sheet) return;
  var back = document.querySelector('.ms-back');
  function toggle(open) { sheet.hidden = !open; back.hidden = !open; }
  document.querySelector('[data-more-open]').addEventListener('click', function () { toggle(sheet.hidden); });
  back.addEventListener('click', function () { toggle(false); });
  document.addEventListener('keydown', function (e) { if (e.key === 'Escape') toggle(false); });
})();

/* popup cards: phases / sections */
(function () {
  document.addEventListener('click', function (e) {
    var opener = e.target.closest('[data-open]');
    if (opener) {
      var d = document.getElementById(opener.getAttribute('data-open'));
      if (d && d.showModal) d.showModal();
      return;
    }
    var closer = e.target.closest('[data-close]');
    if (closer) { closer.closest('dialog').close(); return; }
    if (e.target.tagName === 'DIALOG') e.target.close();   // backdrop par click
  });
})();
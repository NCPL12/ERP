// App-wide guard against repeated clicks and duplicate form submissions.
// shortcut: covers jQuery ajax and form submits, not fetch(); a Save that opens a confirm box locks the confirm button, not Save.
(function () {
	var clicked = null; // button whose click handlers are running now
	var busy = [];      // buttons waiting for their ajax requests
	var freedAt = 0;

	function lock(el) {
		el.classList.add('btn-busy');
		el.setAttribute('aria-disabled', 'true');
	}

	function unlock(el) {
		el.classList.remove('btn-busy');
		el.removeAttribute('aria-disabled');
	}

	// Capture phase, so a repeat click is dropped before any page handler sees it.
	window.addEventListener('click', function (e) {
		var btn = e.target.closest && e.target.closest('button, input[type=button], input[type=submit], a.btn');
		if (!btn) return;
		// timeStamp check drops clicks queued while a synchronous (async:false) request froze the page.
		if (btn.classList.contains('btn-busy') || e.timeStamp < btn.freedAt || e.timeStamp < btn.coolUntil) {
			e.preventDefault();
			e.stopImmediatePropagation();
			return;
		}
		clicked = btn;
		// Pages that set lockAllButtons also lock buttons that never call the server, for one second.
		if (window.lockAllButtons) {
			btn.coolUntil = e.timeStamp + 1000;
			btn.classList.add('btn-cooling');
			setTimeout(function () { btn.classList.remove('btn-cooling'); }, 1000);
		}
		setTimeout(function () { clicked = null; }, 0);
	}, true);

	// A marker class, not the disabled property: disabled would cancel a native submit and clobber role-based disabling.
	$(document).ajaxSend(function () {
		if (clicked && busy.indexOf(clicked) < 0) {
			busy.push(clicked);
			lock(clicked);
		}
	});

	// ajaxStop, not per request: a "validate, then save" chain stays locked until the save ends.
	$(document).ajaxStop(function () {
		freedAt = performance.now();
		busy.forEach(function (btn) {
			btn.freedAt = freedAt;
			unlock(btn);
		});
		busy = [];
	});

	function releaseForm(form) {
		form.isSent = false;
		$(form).find('.btn-busy').each(function () { unlock(this); });
	}

	// On window so every page handler has already had its chance to preventDefault().
	$(window).on('submit', function (e) {
		var form = e.target;
		if (e.isDefaultPrevented()) return;
		if (form.isSent) {
			e.preventDefault();
			return;
		}
		form.isSent = true;
		$(form).find('button:not([type=button]):not([type=reset]), input[type=submit]').each(function () { lock(this); });
		// Downloads and new-tab reports leave this page open, so unlock them again.
		if ((form.getAttribute('method') || 'get').toLowerCase() !== 'post' || form.target) {
			setTimeout(function () { releaseForm(form); }, 3000);
		}
	});

	// Back button can restore the page from cache with forms still locked.
	window.addEventListener('pageshow', function (e) {
		if (e.persisted) $('form').each(function () { releaseForm(this); });
	});

	$('<style>.btn-busy,.btn-cooling{opacity:.65;cursor:wait !important}</style>').appendTo('head');
})();

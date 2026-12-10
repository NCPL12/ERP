// Offer the drafts of the document being edited. `drafts` is newest first; `open(id)` loads one.
function chooseDraft(drafts, open) {
	function when(ms) {
		var d = new Date(ms);
		function two(n) { return (n < 10 ? "0" : "") + n; }
		return two(d.getDate()) + "-" + two(d.getMonth() + 1) + "-" + d.getFullYear()
			+ " " + two(d.getHours()) + ":" + two(d.getMinutes()) + ":" + two(d.getSeconds());
	}
	if (!drafts.length) { return; }
	if (drafts.length === 1) {
		if (window.confirm("You have a draft of changes to this document, saved " + when(drafts[0].updated)
				+ ".\nLoad it? (Cancel keeps it in My Drafts.)")) {
			open(drafts[0].id);
		}
		return;
	}
	var $box = bootbox.dialog({
		title: "You have " + drafts.length + " drafts for this document",
		closeButton: false, onEscape: true,
		message: '<p>Choose which one to load. The others stay in My Drafts.</p><div class="list-group draftChoices"></div>',
		buttons: { none: { label: "Don't load any", className: "btn-default" } }
	});
	drafts.forEach(function (d, i) {
		var $choice = $('<button type="button" class="list-group-item list-group-item-action"></button>')
			.append($('<strong></strong>').text("Saved " + when(d.updated)))
			.append(i === 0 ? '<span class="badge badge-success ml-2">Latest</span>' : "")
			// .text() keeps a typed PO number from being read as HTML
			.append($('<div class="small text-muted"></div>').text(d.title))
			.on("click", function () { $box.modal("hide"); open(d.id); });
		$box.find(".draftChoices").append($choice);
	});
}

// Asked just before an edit is submitted. Synchronous, so the submit can simply be cancelled.
// If the question itself fails, the server still checks when it saves.
function changedByOthers(path, id, $itemIds) {
	var changed = false;
	$.ajax({
		type: "POST", url: contextRoot + "api/" + path, async: false,
		data: { id: id, openedState: $("#openedState").val(),
			itemIds: $itemIds.map(function () { return this.value; }).get().join(",") },
		success: function (errors) {
			if ($.isArray(errors) && errors.length) { changed = true; $.error(errors[0]); }
		}
	});
	return changed;
}

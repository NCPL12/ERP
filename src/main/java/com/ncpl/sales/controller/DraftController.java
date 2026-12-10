
package com.ncpl.sales.controller;

import java.security.Principal;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ncpl.sales.model.FormDraft;
import com.ncpl.sales.repository.FormDraftRepo;

/**
 * Drafts of every module; SecurityConfig gives each module path its own permission.
 * Every lookup is by owner, so users only ever see their own.
 */
@RestController
@RequestMapping("/api/draft")
public class DraftController {

	static final String SO = "SO", PO = "PO", GRN = "GRN", DC = "DC";
	private static final int MAX_PAYLOAD = 2_000_000;

	@Autowired
	FormDraftRepo repo;

	@GetMapping("/{module}")
	public List<Map<String, Object>> list(@PathVariable String module, Principal me, @RequestParam(defaultValue = "false") boolean deleted) {
		return rows(repo.findByOwnerAndTypeOrderByUpdatedDesc(me.getName(), type(module)), deleted);
	}

	/** My Drafts: every module in one call, limited to those the user may edit. */
	@GetMapping
	public List<Map<String, Object>> listAll(Authentication me, @RequestParam(defaultValue = "false") boolean deleted) {
		Set<String> held = AuthorityUtils.authorityListToSet(me.getAuthorities());
		List<FormDraft> mine = new ArrayList<>(repo.findByOwnerOrderByUpdatedDesc(me.getName()));
		mine.removeIf(d -> !held.contains(permission(d.getType())));
		return rows(mine, deleted);
	}

	private static List<Map<String, Object>> rows(List<FormDraft> drafts, boolean deleted) {
		List<Map<String, Object>> out = new ArrayList<>();
		for (FormDraft d : drafts) {
			if ((d.getDeletedAt() != null) != deleted) {
				continue;
			}
			Map<String, Object> row = new LinkedHashMap<>();
			row.put("id", d.getId());
			row.put("type", d.getType());
			row.put("title", d.getTitle());
			row.put("updated", d.getUpdated().getTime());
			row.put("refId", d.getRefId());
			out.add(row);
		}
		return out;
	}

	// the same permissions SecurityConfig puts on each module's path
	private static String permission(String type) {
		switch (type) {
		case SO: return "SALES_ORDER_EDIT";
		case PO: return "PURCHASE_EDIT";
		case GRN: return "GRN_EDIT";
		case DC: return "DELIVERY_CHALLAN_EDIT";
		default: return null;
		}
	}

	@GetMapping("/{module}/{id}")
	public ResponseEntity<?> get(@PathVariable String module, @PathVariable Long id, Principal me) {
		FormDraft d = live(module, id, me);
		return d == null ? gone() : ResponseEntity.ok(d);
	}

	/** Body: {title, payload, refId} for a new draft, plus {id, version} to update one. */
	@PostMapping("/{module}")
	public ResponseEntity<?> save(@PathVariable String module, @RequestBody FormDraft in, Principal me) {
		if (in.getPayload() == null || in.getPayload().length() > MAX_PAYLOAD) {
			return ResponseEntity.badRequest().body("Draft is empty or too large");
		}
		FormDraft d;
		if (in.getId() == null) {
			d = new FormDraft();
			d.setType(type(module));
			d.setOwner(me.getName());
			d.setRefId(in.getRefId());
		} else {
			// never insert on update: an old tab must not bring back a submitted or deleted draft
			d = live(module, in.getId(), me);
			if (d == null) {
				return gone();
			}
			if (!d.getVersion().equals(in.getVersion())) {
				return ResponseEntity.status(HttpStatus.CONFLICT).body("Draft was changed elsewhere. Reload it first.");
			}
		}
		String title = in.getTitle() == null ? "" : in.getTitle();
		d.setTitle(title.substring(0, Math.min(title.length(), 255)));
		d.setPayload(in.getPayload());
		d.setUpdated(new Date());
		d = repo.saveAndFlush(d);

		Map<String, Object> out = new LinkedHashMap<>();
		out.put("id", d.getId());
		out.put("version", d.getVersion());
		return ResponseEntity.ok(out);
	}

	@PostMapping("/{module}/{id}/delete")
	public ResponseEntity<?> delete(@PathVariable String module, @PathVariable Long id, Principal me) {
		FormDraft d = live(module, id, me);
		if (d == null) {
			return gone();
		}
		d.setDeletedAt(new Date());
		repo.saveAndFlush(d);
		return ResponseEntity.ok().build();
	}

	@PostMapping("/{module}/{id}/restore")
	public ResponseEntity<?> restore(@PathVariable String module, @PathVariable Long id, Principal me) {
		FormDraft d = repo.findByIdAndOwnerAndType(id, me.getName(), type(module));
		if (d == null) {
			return gone();
		}
		d.setDeletedAt(null);
		repo.saveAndFlush(d);
		return ResponseEntity.ok().build();
	}

	/** The caller's own draft, unless it is deleted. */
	private FormDraft live(String module, Long id, Principal me) {
		FormDraft d = repo.findByIdAndOwnerAndType(id, me.getName(), type(module));
		return d == null || d.getDeletedAt() != null ? null : d;
	}

	// exact lower-case names only: the security rules match these paths
	private static String type(String module) {
		switch (module) {
		case "so": return SO;
		case "po": return PO;
		case "grn": return GRN;
		case "dc": return DC;
		default: throw new IllegalArgumentException("Unknown draft module: " + module);
		}
	}

	private static ResponseEntity<?> gone() {
		return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Draft not found. It may be submitted or deleted.");
	}
}
 
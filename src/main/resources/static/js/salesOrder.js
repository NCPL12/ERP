/* ---- Payment terms (step 2 of the Billing and Shipping popup) ---- */
var PT_FIELDS = {adv: "ptAdvance", tds: "ptTds", sup: "ptSupply", ins: "ptInstall", tst: "ptTesting", hov: "ptHandover", ret: "ptRetention"};
function ptTotal(){
	var t = 0;
	$.each(PT_FIELDS, function(k, id){ t += parseFloat($("#" + id).val()) || 0; });
	return Math.round(t * 100) / 100;
}
function ptValid(){
	return ptTotal() === 100 && $("#ptPeriod").val() !== "";
}
function ptRefresh(){
	var t = ptTotal();
	$("#ptTotal").text(t);
	$("#ptTotalMsg").text(t === 100 ? "\u2713" : (t > 100 ? "exceeds 100" : "must be 100"))
		.css("color", t === 100 ? "#28a745" : "#dc3545");
	$("#saveSoBtn").prop("disabled", !ptValid());
}
/* Posted as the "paymentTerms" JSON param; the server saves it in tbl_so_payment_terms. */
function ptSerialize(){
	var o = {};
	$.each(PT_FIELDS, function(k, id){ o[k] = parseFloat($("#" + id).val()) || 0; });
	o.days = parseInt($("#ptPeriod").val(), 10) || 0;
	o.pdc = $("#ptPdc").is(":checked");
	return JSON.stringify(o);
}
function ptLoad(o){
	$.each(PT_FIELDS, function(k, id){ $("#" + id).val(o && o[k] ? o[k] : ""); });
	$("#ptPeriod").val(o && o.days ? String(o.days) : "");
	$("#ptPdc").prop("checked", !!(o && o.pdc));
	ptRefresh();
}
/* Edit screen: fetch the saved terms of this SO (none for SOs created before the table existed). */
function ptLoadFor(soId){
	if(!soId){ ptLoad(null); return; }
	$.ajax({url: api.SO_PAYMENT_TERMS + soId + "/payment-terms", type: "GET"})
		.done(ptLoad)
		.fail(function(){ ptLoad(null); });
}
function soShowStep(n){
	$("#soStep1").toggle(n === 1);
	$("#soStep2").toggle(n === 2);
	$("#soAddressSlectionPopup .modal-dialog").toggleClass("soPayStep", n === 2); // narrower dialog for the compact form
	$("#soNextBtn").toggle(n === 1);
	$("#soBackBtn, #saveSoBtn").toggle(n === 2);
	if(n === 2){ ptRefresh(); }
}
$(document).on("input change", ".ptInput, #ptPeriod", ptRefresh);
$(document).on("click", "#soBackBtn", function(){ soShowStep(1); });
$(document).on("click", "#soNextBtn", function(){
	if(!$("#shippingAddressDropdown").val()){
		$.error("Please select shipping address");
		return;
	}
	soShowStep(2);
});
/* ---- end payment terms ---- */

/**
 *
 */
var itemName;
var unitName;

// true when the logged-in user's role may change quantity on locked (PO/DC-created) sales items
var canEditLockedQty = false;
// Amendment mode (opened from the amendment mail link): the SO is read-only, except the
// design button of items that were amended. Runs after the lock check so the lock cannot re-enable anything.
function isAmendmentMode(){ return $("#amendmentMode").val() === "true"; }
function applyAmendmentMode(){
	$("#salesTable").addClass("amd-on");
	$("#salesOrderForm1 input, #salesOrderForm1 select, #salesOrderForm1 textarea, #salesTable input, #salesTable select").attr("disabled", true);
	$("#saveSoBtn, #saveSalesOrder, #resetSalesOrder, .add, .deleteButton").hide();
	$("#salesTable > tbody > tr").each(function(i){
		var amd = parseFloat(canEditLockedQty ? $("#amdHidden"+i).val() : $("#amdQty"+i).val()) || 0;
		if(!canEditLockedQty){
			// Non-permitted view: Qty holds the total, so show base = total - amendment
			var total = parseFloat($("#qty"+i).val()) || 0;
			$("#qty"+i).val(total - amd);
			$("#totalQty"+i).val(total);
		}
		if(amd !== 0){
				$(this).addClass("amd-changed");
			enableDesignAddBtn(i);
			$("#designTd"+i).css("visibility", "visible");
		}
	});
}

// AMDQTY / Total QTY cells: hidden unless the table has class amd-on (set only for permitted users).
// A class rule (not inline display) so rows added later are shown too.
$("<style>.amd-col{display:none !important}#salesTable.amd-on .amd-col{display:table-cell !important}"
	+ "#salesTable tr.amd-changed > td{background:#fff3cd !important;box-shadow:inset 4px 0 0 #f0ad4e}"
	+ "#salesTable tr.amd-changed input{background:#fff3cd !important;font-weight:bold}</style>").appendTo("head");
$(function(){
	$.get(api.SO_QTY_EDIT_ME, function(r){
		canEditLockedQty = !!(r && r.allowed);
		if(canEditLockedQty){
			$("#salesTable").addClass("amd-on");
			// totals rows sit after the AMDQTY column, so widen their spacer
			$("#table-footer td[colspan='6']").attr("colspan", 7);
			if(!$("#salesItemId0").val()){ applyAmdColumn(0); }
		}
	});
});

// AMDQTY columns (permitted users only): Qty = base quantity, AMDQTY = +/- amendment,
// Total QTY = Qty + AMDQTY. The total is posted as items[i].quantity, so the saved quantity is the total.
function applyAmdColumn(key){
	if(!canEditLockedQty || $("#qty"+key).length==0){ return; }
	$("#qty"+key).removeAttr("name");
	// AMDQTY box is the editable new quantity (mirrors Qty); the +/- delta is derived and posted as amendedQuantity
	$("#amdQty"+key).removeAttr("name");
	// Qty of an existing item is locked for permitted users (change AMDQTY instead); new rows can still type Qty
	if($("#salesItemId"+key).val()){ $("#qty"+key).attr("readonly", true); }
	if($("#totalHidden"+key).length==0){
		$("#qty"+key).after('<input type="hidden" id="totalHidden'+key+'" name="items['+key+'].quantity"/>'
			+ '<input type="hidden" id="amdHidden'+key+'" name="items['+key+'].amendedQuantity"/>');
	}
	recalcTotalQty(key);
}
function recalcTotalQty(key){
	var base = parseFloat($("#qty"+key).val()) || 0;
	var total = parseFloat($("#amdQty"+key).val());
	if(isNaN(total)){ total = base; }
	$("#totalQty"+key).val(total);
	$("#totalHidden"+key).val(total);
	$("#amdHidden"+key).val(total - base);
}
$(document).on("change input", ".qty, .amdQty", function(){
	if(!canEditLockedQty){ return; }
	var key = $(this).closest("tr").index();
	// a typed Qty (new row only; existing rows are readonly) is copied into AMDQTY
	if($(this).hasClass("qty")){ $("#amdQty"+key).val($(this).val()); }
	recalcTotalQty(key);
});

// Non Billable client POs (any spelling, any case) do not need the client PO PDF.
function isNonBillablePo(po){
	if(!po){ return false; }
	return String(po).toLowerCase().replace(/[\s-]/g,"").indexOf("nonbillable") !== -1;
}

// On edit: show a download link if this SO has a stored client PO PDF.
// Defined at file scope so getSalesOrderById (outside the ready block) can call it.
function showClientPoDownload(salesOrderId){
	var $link = $("#clientPoFileDownload");
	$link.hide();
	if(!salesOrderId){ return; }
	var base = api.FILE_DOWNLOAD;
	$.ajax({
		url: base.replace(/\/download$/, "/exists") + "/" + salesOrderId,
		type: 'GET',
		dataType: 'json',
		success: function(resp){
			if(resp && resp.exists){
				$link.attr("href", base + "/" + salesOrderId).show();
			}
		}
	});
}
var designTable
var getAmountBound = false;
var bulkLoading = false;
var unitOptionsHtml = null;
$(document).ready(function () {
	// Show loader immediately on page init for new_salesOrder and tie to global AJAX
	if (typeof showLoader === 'function') { try { showLoader(); } catch(e) {} }
	if (typeof $(document).ajaxStart === 'function') {
		$(document).ajaxStart(function(){ if (typeof showLoader === 'function') { try { showLoader(); } catch(e) {} } });
		$(document).ajaxStop(function(){ if (typeof hideLoader === 'function') { try { hideLoader(); } catch(e) {} } });
	}
	// Fallback: if no AJAX is pending shortly after ready, hide loader
	setTimeout(function(){
		try {
			if (typeof $ !== 'undefined' && $.active === 0 && typeof hideLoader === 'function') { hideLoader(); }
		} catch(e) {}
	}, 400);

	if(role=="STORE"){

		$("#saveSalesOrder").prop("disabled",true);
	}
	//getPartyList();
	$("#SalesVal").hide();
	$(".amount").attr("readonly","readonly");
	$(".total").attr("readonly","readonly");
	$(".gst").attr("readonly","readonly");
	$(".grandTotal").attr("readonly","readonly");
	getAmount();
	//checkForEmptyValidation();
	//addSalesOrder();
	deleteSalesOrder();
	//getAmount();

	  $( "#clientPoDate" ).datepicker({ dateFormat: 'dd-mm-yy' });
	  $( "#projectClosureDate" ).datepicker({ dateFormat: 'dd-mm-yy' });
	  // Prevent bubbling of frequent key events from table inputs
	  $(document).on('keyup keypress input', '#salesTable input, #salesTable select', function(e){ e.stopPropagation(); });
	//to display sales list view page
	if(salesOrderObj!=""){
		$("#designColumnHeader").show();
		getSalesOrderById(salesOrderObj.id);

	}

	$("#partyDropDown option:not(:first)").remove();
	$.each(customerPartyList, function( key, value ) {
		var customerPartyList = value.partyName;
		customerPartyList = customerPartyList.split(' ');
		if (customerPartyList.length > 100) {
			customerPartyList.splice(100);
		}
		customerPartyList = customerPartyList.join(' ');
		var length = $.trim(customerPartyList).length;
		if (length > 25) {
			customerPartyList = $.trim(customerPartyList).substring(0, 25) + "....";
		}
		$('#partyDropDown').append('<option value=' + value.id + '>' + customerPartyList + '</option>');
		});

	//get party
	 $(document).on('change','#partyDropDown',function(){
		var partyId = $('#partyDropDown').val()
		$('#party').val(partyId);
		if(partyId=="C1143"){
		$("#gstRow").css("display","none");
		$("#taxDropDownRow").css("display","none");
		}else{
			$("#gstRow").show();
			$("#taxDropDownRow").show();
		}
	 })
	 $(document).on('change','#clientPoNumber',function(){
		var clientPo=$("#clientPoNumber").val();
		$('#clientPo').val(clientPo);
		updateClientPoFileRequirement();
	 })
     // Client PO PDF is required unless the PO number is Non Billable (existing SOs already have one saved)
		 function updateClientPoFileRequirement(){
			var isEdit = $("#soId").val() !== undefined && $("#soId").val() !== "";
			var required = !isEdit && !isNonBillablePo($("#clientPoNumber").val());
			$("#clientPoFileReq").toggle(required);
			$("#clientPoFile").attr("title", isEdit ? "Leave empty to keep the PDF already saved." :
				(required ? "Client PO PDF (required)" : "Client PO PDF (not needed for Non Billable)"));
		 }
		 $(document).on('change','#clientPoFile',function(){
			var f = this.files && this.files[0];
			$("#clientPoFileLabel").text(f ? f.name : "Choose PDF");
			window.clientPoPdfVerified = false;
			if(f && f.type !== "application/pdf" && !/\.pdf$/i.test(f.name)){
				$.error("Client PO file must be a PDF");
				$(this).val("");
			}
		 })
	     $(document).on('change','#clientPoDate',function(){
		var clientPoDate=$("#clientPoDate").val();
		$('#poDate').val(clientPoDate);
	 })

	    itemName = itemList.map(({ itemName }) => itemName);
    $(".description").attr("autocomplete","off");
    $(".description").attr("spellcheck","false");
    $(".description").attr("autocapitalize","off");
    $(".description").attr("autocorrect","off");
    if ($.fn && typeof $.fn.autocomplete === 'function') {
        var $desc = $(".description");
        if ($desc.data('ui-autocomplete') || $desc.data('autocomplete')) {
            $desc.autocomplete('destroy');
        }
    }
		$(document).off('keyup keypress input', '.description');
		$(document).on('keyup keypress input', '.description', function(e){ e.stopImmediatePropagation(); });
	/* $(document).on("mouseover",".description",function(){
		 var description=$(this).val();
		 $(".description").tooltip({
			 content:description
		 });
	 })*/


	 $.each(unitsList,function(index,value){
			$("#unit0").append('<option value='+value.id+'>'+value.name+'</option>');
		});

		 $(document).on("click", ".add" , function() {
			 addSalesOrder();
		 });

	 $.each(itemList,function(index,value){
			$("#itemModel0").append('<option value='+value.id+'>'+value.model+'</option>');
		});
	 if(salesOrderObj!=""){
	     // Removed per-keystroke qty handler to reduce typing lag; change handler below will handle UI updates

	 $(document).on('change', '.qty', function () {
		 var index=$(this).closest("tr").index();
		 var salesItemId=$("#salesItemId"+index).val();
		 var qty=$(this).val();
		 if(salesItemId!=""){
		 if(qty==0){
			 $("#designTd"+index).css("visibility", "hidden");
		 }else{
			 $("#designTd"+index).css("visibility", "visible");
		 }
		 }

	 });
	 }

	 designValidation();

	 $("#designModal .modal-dialog").draggable({
	      handle: ".modal-header"
	    });
});
$(document).on("blur", ".unitPrice,.servicePrice", function (e) {
    if(this.value.match(/\-/))
        this.value=this.value.replace(/\D/g,'')
});

//validation to enter only number or float value for qty.

	function getPartyList(){
	$.ajax({
	    Type:'GET',
	    url : api.PARTY_LIST,
	    dataType:'json',
	    success  : function(response){

			$("#partyDropDown option:not(:first)").remove();
	 	$.each(response, function( key, value ) {
				var clientList = value.partyName;
				clientList = clientList.split(' ');
				if (clientList.length > 100) {
					clientList.splice(100);
				}
				clientList = clientList.join(' ');
				var length = $.trim(clientList).length;
				if (length > 30) {
					clientList = $.trim(clientList).substring(0, 30) + "....";
				}
				$('#clientsDropdown').append('<option value=' + value.id + '>' + clientList + '</option>');
	 		});
	    },
		complete:function(resp){
			if(resp.status==500){
				$.error("Error occurred with error code : " + resp.responseJSON["errorCode"] + " and error message : "+ resp.responseJSON["errorMessage"])
			}
		},
		error : function(e) {
			console.log(e);
		}
	  });
}


//check for empty value after clicking on save button
	function checkForEmptyValidation(){
		$("#save").on("click", function(){
			$('table > tbody  > tr > td > input').each(function(index, input) {
				 if ($(this).val().trim() === '') {
		                $(this).addClass("has-error")
						//$('.para').text("please enter all fields").css("color","#ff0000")
		                $("#SalesVal").show();
		            }
			});
		});
	}

//validating quantity on only allowing numeric values
/*$(document).on("focusout",".qty,.designQty",function(e) {
        var qtyValue = this.value;
		var digits= new RegExp(/^[0-9]+$/);
		var floatNum= new RegExp(/^[+-]?\d+(\.\d+)?$/);
        //if (qtyValue.match(digits)||qtyValue.match(floatNum)||qtyValue=="") {
		if (qtyValue.match(digits)||qtyValue=="") {

		}
		else{
     	$.error("only digits are allowed for qty");
		}
    });*/

	//adding rows on click of add button
	function addSalesOrder(){

		 var newRow = $("<tr>");
		 var row=document.getElementById('table-body').rows.length;
		 var rowCount = row+1;
		 var arraycount = rowCount-1;

        var columns = "";
	    columns += '<td width="5%"><input type="text" class="form-control PositionofTextbox slNo" id="slNo'+ arraycount +'" name="items['+arraycount+'].slNo" path="items['+arraycount+'].slNo"/></td>';
	    columns += '<td width="35%" class="CellWithComment"><input type="text" class="form-control PositionofTextbox description" autocomplete="off" id="description'+ arraycount +'" name="items['+arraycount+'].description" path="items['+arraycount+'].description"/><span id="descriptionDiv'+arraycount+'"></td>';
	    columns += '<td width="5%"><input type="text" class="form-control PositionofTextbox" id="modelNo'+ arraycount +'" name="items['+arraycount+'].modelNo" path="items['+arraycount+'].modelNo"/></td>';
	    columns += '<td width="5%"><input type="text" class="form-control PositionofTextbox" id="hsnCode'+ arraycount +'" name="items['+arraycount+'].hsnCode" path="items['+arraycount+'].hsnCode"/></td>';
	    columns += '<td width="5%"><input type="text" class="form-control PositionofTextbox" id="servicehsnCode'+ arraycount +'" name="items['+arraycount+'].servicehsnCode" path="items['+arraycount+'].servicehsnCode"/></td>';
	    columns += '<td width="8%"><input type="text" class="form-control PositionofTextbox qty" id="qty'+ arraycount +'" name="items['+arraycount+'].quantity" path="items['+arraycount+'].qty" value="0"/><span id="qtyDiv'+arraycount+'"></span></td>';
	    columns += '<td width="6%" class="amd-col"><input type="text" class="form-control PositionofTextbox amdQty alignright" id="amdQty'+ arraycount +'" name="items['+arraycount+'].amendedQuantity" value="0"/></td>';
	    columns += '<td width="7%"><select class="form-control PositionofTextbox unit" id="unit'+arraycount+'" name="items['+arraycount+'].unit" path="items['+arraycount+'].unit" ><option value="">Select Unit:</option></select><span id="unitDiv'+arraycount+'"></span></td>';
	    columns += '<td width="9%"><input type="text" class="form-control PositionofTextbox unitPrice alignright"  id="unitPrice'+ arraycount +'" name="items['+arraycount+'].unitPrice" path="items['+arraycount+'].unitPrice"  value="0.0"/><span id="unitPriceDiv'+arraycount+'"></span></td>';
	    columns += '<td width="9%"><input type="text" class="form-control PositionofTextbox servicePrice alignright"  id="servicePrice'+ arraycount +'" name="items['+arraycount+'].servicePrice" path="items['+arraycount+'].serivicePrice"  value="0.0"/><span id="servicePriceDiv'+arraycount+'"></span></td>';
	    columns += '<td width="11%"><input type="text" class="form-control PositionofTextbox amount alignright"  id="amount'+ arraycount +'" name="items['+arraycount+'].amount" path="items['+arraycount+'].amount" readonly="readonly"  value="0.0"/><span id="amountDiv'+arraycount+'"></span></td>';

	    columns += '<td align="center"><i class="deleteButton fa fa-trash" aria-hidden="true"></i></td>';
	    columns += '<td class="hideTd" id="designTd'+arraycount+'" align="center"><a href="#" aria-hidden="true" class="design" id="design'+arraycount+'">Design</a></td>';
	    columns += '<td class="hideTd"><input type="hidden" id="salesItemId'+arraycount+'" name="items['+arraycount+'].id"/></td>';
	    columns +='<td style="display:none" id="toggleBriefTd'+arraycount+'" class="toggleBriefTd hideTd"><input type="checkbox" id="toggleBrief'+arraycount+'" class="toggleBrief"></td>';
        newRow.append(columns);
         $("#table-body").append(newRow);
         applyAmdColumn(arraycount);
         // Check if expand all header should be shown/hidden after adding new row
         if (!bulkLoading) { toggleExpandAllHeader(); }
        // Ensure no suggestions/autocomplete on description for new row as well
        var $desc2 = newRow.find(".description");
        $desc2.attr("autocomplete","off");
        $desc2.attr("spellcheck","false");
        $desc2.attr("autocapitalize","off");
        $desc2.attr("autocorrect","off");
        if ($.fn && typeof $.fn.autocomplete === 'function') {
            if ($desc2.data('ui-autocomplete') || $desc2.data('autocomplete')) {
                $desc2.autocomplete('destroy');
            }
        }
			$(document).off('keyup keypress input', '.description');
			$(document).on('keyup keypress input', '.description', function(e){ e.stopImmediatePropagation(); });
        
        		/*unitName = unitsList.map(({ name }) => name);
    		$(".unit").autocomplete({
    		       source: unitName
    		     });*/
			if (unitOptionsHtml === null) {
				unitOptionsHtml = "";
				$.each(unitsList,function(index,value){
					unitOptionsHtml += '<option value='+value.id+'>'+value.name+'</option>';
				});
			}
			$("#unit" + arraycount).append(unitOptionsHtml);
			if (!bulkLoading) { $("#unit" + arraycount).select2({ dropdownAutoWidth: true }); }
	}

	$(document).on("change",".unit",function(){
		var index=$(this).closest("tr").index();
		var unitName=$("#unit"+index).find("option:selected").text()
		if(unitName=="Heading"){
			$("#qty"+index).val(0.0);
			$("#qty"+index).attr("readonly",true);
			$("#unitPrice"+index).val(0.0);
			$("#servicePrice"+index).val(0.0);
			$("#modelNo"+index).val("");
			$("#hsnCode"+index).val("");
			$("#servicehsnCode"+index).val("");
			$("#servicePrice"+index).attr("readonly",true);
			$("#unitPrice"+index).attr("readonly",true);
			$("#modelNo"+index).attr("readonly",true);
			$("#hsnCode"+index).attr("readonly",true);
			$("#servicehsnCode"+index).attr("readonly",true);
		}else{
			$("#qty"+index).attr("readonly", canEditLockedQty && !!$("#salesItemId"+index).val());
			$("#servicePrice"+index).attr("readonly",false);
			$("#unitPrice"+index).attr("readonly",false);
			$("#modelNo"+index).attr("readonly",false);
			$("#hsnCode"+index).attr("readonly",false);
			$("#servicehsnCode"+index).attr("readonly",false);
		}
	})


	/**get sales item list by sales order id and display on double click of sales list **/
	function getSalesOrderById(soId){
		showLoader();
		//className String is used to differentiate. since this api is used many places
		var className="so";
		var partyId=salesOrderObj.party.id;
		if(partyId=="C1143"){
			$("#gstRow").css("display","none");
			$("#taxDropDownRow").css("display","none");
			}else{
				$("#gstRow").show();
				$("#taxDropDownRow").show();
			}
	 $("#soId").val(soId);
	$("#saveSalesOrder").html("Update");

	$('#party').val(salesOrderObj.party.id);

	var poDate=salesOrderObj.clientPoDate;
	$("#clientPoDate").replaceWith('<input type="text" class="form-control PositionofTextbox" style="width:150px" id="poDateVal" name="clientPoDate">');
	if(poDate==null || poDate==""){
		$("#poDateVal").val("");
	}else{
		var dateObj = new Date(poDate);
		var day = String(dateObj.getDate()).padStart(2, '0');
		var month = String(dateObj.getMonth() + 1).padStart(2, '0');
		var year = dateObj.getFullYear();
		var formattedDate = day + "-" + month + "-" + year;
		$("#poDateVal,#clientPoDate").val(formattedDate);
		$("input#clientPoDate").val(formattedDate);
	}
	if(userName!="surendra"){
		$('#poDateVal,clientPoDate').attr("readonly","readonly");
		$('#clientPoNumber').attr("readonly","readonly");
	}else{
		$('#poDateVal,clientPoDate').attr("readonly",false);
		$('#clientPoNumber').attr("readonly",false);
		$('#poDateVal,clientPoDate').datepicker({ dateFormat: 'dd-mm-yy' });
	}

	//$('#clientPoDate').datepicker({ dateFormat: 'dd-mm-yy' });
	//$('#clientPoNumber').attr("readonly","readonly");
	$("#clientPoNumber,#clientPo").val(salesOrderObj.clientPoNumber);
	showClientPoDownload(soId);
	$("#taxDropDown").val(salesOrderObj.gstRate);

		$.ajax({
		    Type:'GET',
		    url : api.GET_SALES_ITEMS_LIST_BY_SALES_ORDER_ID+"?id="+soId+"&&className="+className,
		    dataType:'json',
		    success  : function(response){
		    	//$(".add").hide();
		    	$("#resetSalesOrder").hide();
		    bulkLoading = true;
		    	$.each(response,function( key, value ){
				    	addSalesOrder();
				//$("#salesTable >tbody>tr>td").find("input").attr("readOnly","readOnly");

				var unitName=value.item_units.name;
				var qty=value.quantity;
			//	$("#designTd"+key).show();
				$("#toggleBriefTd"+key).show();
				$("#design"+key).val(value.id);
				$("#designTd"+key).show();
				updateDesignCompletion(value.id, value.designItems);



				$("#salesItemId"+key).val(value.id)
				$("#slNo"+key).val(value.slNo);
		 	$("#description"+key).val(value.description);
		 	$("#descriptionDiv"+key). addClass('CellComment');
		 	$("#descriptionDiv"+key).html(value.description);
		 	$("#total").val(commaSeparateNumber(salesOrderObj.total));
		 	$("#gst").val(commaSeparateNumber(salesOrderObj.gst));
		 	$("#grandTotal").val(commaSeparateNumber(salesOrderObj.grandTotal));
				$("#modelNo"+key).val(value.modelNo);
				$("#hsnCode"+key).val(value.hsnCode);
				$("#servicehsnCode"+key).val(value.servicehsnCode);
				var amdVal = parseFloat(value.amendedQuantity) || 0;
				$("#qty"+key).val(canEditLockedQty ? value.quantity - amdVal : value.quantity);
				// permitted users: AMDQTY box = current total (editable); others keep the hidden delta
				$("#amdQty"+key).val(canEditLockedQty ? value.quantity : amdVal);
				applyAmdColumn(key);
				var unitPrice = commaSeparateNumber(value.unitPrice);
				$("#unitPrice"+key).val(unitPrice);
				var servicePrice = commaSeparateNumber(value.servicePrice);
				$("#servicePrice"+key).val(servicePrice);
				var amountPrice = commaSeparateNumber(value.amount);
				$("#amount"+key).val(amountPrice);

				/*$("#unit"+key).replaceWith('<input type="text" class="form-control PositionofTextbox unit" id="unitVal'+key+'" name="items[' +key+ '].unit">');
				$('#unitVal'+key).val(value.item_units.name);
				$('#unitVal'+ key).next(".select2-container").hide();*/
				//$('#unitVal'+key).attr("disabled",true);

				$("#unit"+key).val(value.item_units.id)
				
				
				if(unitName=="Heading"){
					$("#servicePrice"+key).attr("readonly",true);
					$("#unitPrice"+key).attr("readonly",true);
					$("#qty"+key).attr("readonly",true);
					$("#modelNo"+key).attr("readonly",true);
					$("#hsnCode"+key).attr("readonly",true);
					$("#servicehsnCode"+key).attr("readonly",true);
					$("#designTd"+key).css("visibility", "hidden");
				}else{
					$("#servicePrice"+key).attr("readonly",false);
					$("#unitPrice"+key).attr("readonly",false);
					$("#qty"+key).attr("readonly",canEditLockedQty);
					$("#modelNo"+key).attr("readonly",false);
					$("#hsnCode"+key).attr("readonly",false);
					$("#servicehsnCode"+key).attr("readonly",false);
					$("#designTd"+key).css("visibility", "visible");
				}
				 if(qty==0){
					 $("#designTd"+key).css("visibility", "hidden");
				 }else{
					 $("#designTd"+key).css("visibility", "visible");
				 }
				//$(".deleteButton").hide();
		    	});
		    bulkLoading = false;
		    	checkForDcExistsBulk(response.map(function(v){ return v.id; }));
		    	$('#partyDropDown').val(salesOrderObj.party.id);
		    	$('#partyDropDown').select2(salesOrderObj, {id: salesOrderObj.party.id, a_key:salesOrderObj.party.name});
		    	$('#partyDropDown').attr("disabled",true);
		    	$("#taxDropDown").attr("disabled",true);
		    	$("#salesTable >tbody>tr:last").remove();
		    	$("#taxDropDown").trigger('change');
		    	// Show expand all header since data is loaded
		    	showExpandAllHeader();
		    	$('input:not(:button,:submit),textarea,select').change(function () {
		    		isDirty = true;
		    		
		    		});
		    initUnitSelect2InChunks(0);
		    },  
			complete:function(resp){
				hideLoader();
				if(resp.status==500){
					$.error("Error occurred with error code : " + resp.responseJSON["errorCode"] + " and error message : "+ resp.responseJSON["errorMessage"])
				}
			},
			error : function(e) {
				hideLoader();
				console.log(e);
			}
		  });
	}

	function initUnitSelect2InChunks(start) {
		var total = document.getElementById('table-body').rows.length;
		var end = Math.min(start + 40, total);
		for (var i = start; i < end; i++) {
			$("#unit" + i).select2({ dropdownAutoWidth: true });
		}
		if (end < total) {
			setTimeout(function () { initUnitSelect2InChunks(end); }, 0);
		}
	}
	
	
	//bulk version of checkForDcExists: one request for all rows instead of one per row
	function checkForDcExistsBulk(salesItemIds){
		if(salesItemIds.length == 0){
			return;
		}
		$.ajax({
			type : "POST",
			url : api.DC_EXIST_BULK,
			data : { salesItemIds : salesItemIds.join(",") },
			success : function(idsWithDc) {
				var anyDc = false;
				var allRows = $("#salesTable >tbody > tr");
				$.each(salesItemIds, function(key, id){
					var row = allRows.eq(key);
					if(idsWithDc.indexOf(id) !== -1){
						anyDc = true;
						row.find("input,select,button").attr("disabled",true);
						if(canEditLockedQty){
							row.find("input.amdQty").attr("disabled",false);
						}
						disableDesignAddBtn(key);
					}else{
						row.find("input,select,button").attr("disabled",false);
						enableDesignAddBtn(key);
					}
				});
				if(isAmendmentMode()){ applyAmendmentMode(); }
				if(anyDc){
					$('.toggleBrief').attr('disabled', false);
					if(userName=="surendra" || userName=="ashwini"){
						$('.slNo').attr('disabled', false);
					}else{
						$('.slNo').attr('disabled', true);
					}
				}
			},
			complete:function(resp){
				if(resp.status==500){
					$.error("Error occurred with error code : " + resp.responseJSON["errorCode"] + " and error message : "+ resp.responseJSON["errorMessage"])
				}
			},
			error : function(e) {
				console.log(e);
			}
		});
	}

	//function to check dc exist for the particular sales item
	function checkForDcExists(salesItemId,key){
		var row=key+1;
		$.ajax({
			type : "POST",
			url : api.DC_EXIST +"?salesItemId="+salesItemId,
			success : function(response) {
				if(response == true){
					$("#salesTable >tbody").find("tr:eq("+key+")").find("input,select,button").attr("disabled",true);
					if(canEditLockedQty){
						$("#salesTable >tbody").find("tr:eq("+key+")").find("input.amdQty").attr("disabled",false);
					}
					$('.toggleBrief').attr('disabled', false);
					if(userName=="surendra" || userName=="ashwini"){
						$('.slNo').attr('disabled', false);
					}else{
						$('.slNo').attr('disabled', true);
					}
					disableDesignAddBtn(key);
				}else{
					$("#salesTable >tbody").find("tr:eq("+key+")").find("input,select,button").attr("disabled",false);
					enableDesignAddBtn(key);
				}
			},
			complete:function(resp){
				if(resp.status==500){
					$.error("Error occurred with error code : " + resp.responseJSON["errorCode"] + " and error message : "+ resp.responseJSON["errorMessage"])
				}
			},
			error : function(e) {
				console.log(e);
			}
		});
	}

	function disableDesignAddBtn(key){
		$(document).off("click","#design"+key).on("click","#design"+key,function(){
			$("#saveDesign").attr("disabled",true);
			$("#designTable >tbody").find("tr").find("input,select,button").attr("disabled",true);
			$(".addrow").hide();
		})
	}

	function enableDesignAddBtn(key){
		$(document).off("click","#design"+key).on("click","#design"+key,function(){
			$("#saveDesign").attr("disabled",false);
			$("#designTable >tbody").find("tr").find("input,select,button").attr("disabled",false);
			$(".addrow").show();
		})
	}


	$(document).on("change",".toggleBrief", function(){
		var index=$(this).closest("tr").index();
		let inputText =$("input[name='items[" +index+ "].description']").val();
		if($(this).is(':checked')) {

            $("#descriptionDiv"+index).addClass('CellComment');
	 	$("#descriptionDiv"+index).html(inputText).show();
	 	 $('#descriptionDiv'+index).css('display','block');
        } else {
     	$("#descriptionDiv"+index).addClass('CellComment');
          //  $('#descriptionDiv'+index).removeAttr('style');
            $("#descriptionDiv"+index).html(inputText).hide();
        }
	})

	//on click of design link in sales order edit open design popup
	$(document).on("click",".design",function(event){
		event.preventDefault();
		var modalHeaderDesc=$(this).closest("tr").find("td:eq(1)").find("input").val();
		var slNo=$(this).closest("tr").find("td:eq(0)").find("input").val();
		if (modalHeaderDesc.length > 35) {
			modalHeaderDesc = jQuery.trim(modalHeaderDesc).substring(0, 35) + "....";
		}
		var salesItemId=$(this).val();
		 var $designModal = $("#designModal");
		 $designModal.css({ top: "", left: "" });
		 $designModal.find(".modal-dialog").css({ top: "", left: "" });
		 $designModal.modal("show");
		//$("#designModal").modal("show");
		$("#salesItemId").val(salesItemId);
		$("#designHeader").text(slNo+". "+modalHeaderDesc);
		$('#designForm')[0].reset();
		$(".itemModel").val("").trigger('change');
		$("#designTable").find("tbody>tr:not(:first)").remove();
		isDirty = false;
		getDesignItemList(salesItemId);
	})
	$(document).on("change","[id^='itemModel']",function(){
     	let arraycount = this.id.replace("itemModel","");
     	var itemId=$(this).val();
	          $.ajax({
				type : "GET",
				url : api.ITEM_LIST_BYID +"?id="+itemId,
				success : function(response) {
					$("#unitMod"+arraycount).val(response.item_units.name)

				},
				complete:function(resp){
					if(resp.status==500){
						$.error("Error occurred with error code : " + resp.responseJSON["errorCode"] + " and error message : "+ resp.responseJSON["errorMessage"])
					}
				},
				error : function(e) {
					console.log(e);
				}
			});
	});
	//on click of addrow button in design modal
	$(document).on("click",".addrow",function(){
		addDesignRow();
	})

	//on click of addrow button in design modal add rows
	function addDesignRow(){
		 var newRow = $("<tr>");
		 var row=$('#designTable  > tbody  > tr').length;
		 var rowCount = row+1;
		 var arraycount = rowCount-1;

        var columns = "";
        columns += '<td><select class="form-control PositionofTextbox itemModel" name="items['+arraycount+'].itemId" style="width: 100%; padding: 0px;" id="itemModel'+ arraycount +'"><option value="" selected>Select Model No:</option></td>';
        columns += '<td><input type="text" class="form-control PositionofTextbox unit" id="unitMod'+ arraycount +'" /></td>';
	    columns += '<td><input type="text" class="form-control PositionofTextbox designQty" id="quantity'+ arraycount +'" name="items['+arraycount+'].quantity"/></td>';
	    columns += '<td class="addDesignCol"></td>';
	    newRow.append(columns);
        $("#designTable").append(newRow);
        $("#itemModel" + arraycount).select2({ dropdownAutoWidth: true });

        //populate model number
        $.each(itemList,function(index,value){
			$("#itemModel"+ arraycount).append('<option value='+value.id+'>'+value.model+'</option>');
		});
        //change handler is bound once via delegated "[id^='itemModel']" selector above


	}
	//validate design form
	function designValidation(){
		$('#designForm').validate({
			rules: {
			},
			submitHandler:function(form) {

				$("#saveDesign").attr('disabled', 'disabled');
				var designJson = {};
				var items = designTable2Json();
				designJson['salesItemId'] = $('#salesItemId').val();
				designJson['items'] = items;
				for (var i = 0; i < items.length; i++) {
					var itemId=items[i].itemId;
					if(itemId==""|| itemId==undefined){
						$.error("Please select Model Number");
						return false;
					}
				}
				for (var i = 0; i < items.length; i++) {
					var quantity=items[i].quantity;
					row=i+1;
					if(quantity==0|| quantity==undefined){
						$.error("Please enter Quantity greater than 0");
						return false;
					}
					/*var digits= new RegExp(/^[0-9]+$/);
					var floatNum= new RegExp(/^[+-]?\d+(\.\d+)?$/);
			        //if (qtyValue.match(digits)||qtyValue.match(floatNum)||qtyValue=="") {
					if (quantity.match(digits)||quantity=="") {

					}
					else{
			     	$.error("only digits are allowed for qty at row " + row);
			     	return false;
					}*/

				}
				//saveDesign(designJson);
				//var designJson=$(form).form2json();
				//saveDesign(designJson);
				var itemIdList=[];
				for (var i = 0; i < items.length; i++) {
					var itemId=items[i].itemId;
					itemIdList.push(itemId);
				}
				var itemListArray = itemIdList.sort();

				var dupItemArray = [];
				for (var i = 0; i < itemListArray.length - 1; i++) {
				    if (itemListArray[i + 1] == itemListArray[i]) {
				 	dupItemArray.push(itemListArray[i]);
				    }
				}
				if(dupItemArray.length>0){
					$.error("Please enter distinct model No");
					return false;
				}

				// Amendment mode: a model already in the design may be added again as a second row.
				if(isAmendmentMode()){
					saveDesign(designJson);
					return false;
				}

				$.ajax({
					method:'GET',
					url :api.DESIGN_VALIDATE + "?itemIdList="+itemIdList+ "&&salesItemId="+designJson.salesItemId,
					success :function(response){
						if(response==false){
							saveDesign(designJson);

						}else{
							$.error("Model already exist");
						}
					},
					complete:function(resp){
						if(resp.status==500){
							$.error("Error occurred with error code : " + resp.responseJSON["errorCode"] + " and error message : "+ resp.responseJSON["errorMessage"])
						}
					},
					error : function(e) {
						console.log(e);
					}
				});

				$('input:not(:button,:submit),textarea,select').on("focusout input",function () {
					$("#saveDesign").attr('disabled', false);
					});

			}
		});
	}




function designTable2Json(){

    var header = $('#designTable thead tr th').map(function () {
        return $(this).text();
    });

    var tableObj = $('#designTable tbody tr').map(function (i) {
        var row = {};
        $(this).find('td').each(function (i) {
            var rowName = header[i];
            if(rowName == 'Model No') {
         	row["itemId"] = $(this).find("select").val();
            }else if(rowName=='Unit'){
         	 row["unit"] = $(this).find("input").val();
            } else if(rowName=='Quantity'){
         	 row["quantity"] = $(this).find("input").val();
         	}
     	});
     	return row;
 	}).get();
    return tableObj;
	}


	//to save design
	function saveDesign(designJson){
		$.ajax({
			type : "POST",
			url : api.ADD_SO_DESIGN,
			data : JSON.stringify(designJson),
			dataType  : "json",
			contentType: "application/json",
			success : function(response) {
				getDesignItemList(response.salesItemId);
				$('#designForm')[0].reset();
				$(".itemModel").val("").trigger('change');
				$("#designTable").find("tbody>tr:not(:first)").remove();
				$.success("Design saved successfully");
				isDirty = false;
			},
			complete:function(resp){
				if(resp.status==500){
					$.error("Error occurred with error code : " + resp.responseJSON["errorCode"] + " and error message : "+ resp.responseJSON["errorMessage"])
				}
			},
			error : function(e) {
				console.log(e);
			}
		});
	}

	// A saved design item marks this SO line's design as done.
	function updateDesignCompletion(salesItemId, designItems){
		var completed = Array.isArray(designItems) && designItems.length > 0;
		$("#salesTable .design").filter(function(){
			return String($(this).val()) === String(salesItemId);
		}).each(function(){
			$(this).find('.design-completed-star').remove();
			$(this).toggleClass('design-completed', completed)
				.attr('title', completed ? 'Design completed' : 'Design');
		});
	}

	//ajax call to get all the design item list
	function getDesignItemList(salesItemId){
		$.ajax({
			method :'GET',
			url:api.SO_DESIGNITEM_LIST + "?salesItemId=" + salesItemId,
			success:function(response){
				console.log(response);
				designListTable(response);
				updateDesignCompletion(salesItemId, response);

			},
			complete:function(resp){
				if(resp.status==500){
					$.error("Error occurred with error code : " + resp.responseJSON["errorCode"] + " and error message : "+ resp.responseJSON["errorMessage"])
				}
			},
			error : function(e) {
				console.log(e);
			}
		})
	}

	//get all the designation list and display in datatable
	function designListTable(designList){
		designTable= $('#designList').DataTable({
			destroy:true,
			"aaData": designList,
			"aoColumns": [
				{"title": "Model No",
					"width":"30%",
					"mData": "itemId"
				},
				{"title": "Unit",
					"width":"30%",
					"mData": "unit"
				},

				{
					"title":'Quantity',
					"width":"10%",
					"mData":"quantity",

				},
				{	"class":"hideTd",
					"mData": "designId"
				},
				{	"class":"hideTd",
					"mData": "salesItemId"
				},
				{	"class":"hideTd",
					"mData": "itemMasterId"
				},
				{
					"title":'Delete',
					"width":"10%",
					"class":"styleOfSlNo",
					render : function ( mData, type, row,meta ) {
						// amendment mode: designs can be added but not removed
						return isAmendmentMode() ? '' : '<i class="deleteDesignBtn fa fa-trash " aria-hidden="true"></i>';
					}
				}
				]
		});
	}
	//on click of design display confirm bootbox
	$(document).on("click",".deleteDesignBtn",function(){
		var row = designTable.row($(this).closest("tr").get(0));
		var rowData=row.data();
		var id=rowData.id;
		var designId = rowData.designId;
		var salesItemId=rowData.salesItemId;
		var itemId=rowData.itemMasterId;
		bootbox.confirm({
			message: "Do you want to delete?",
			buttons: {
				cancel: {
					label: 'Cancel'
				},
				confirm: {
					label: 'Confirm'
				}
			},
			callback: function (result) {
				result ? deleteDesign(id,salesItemId,designId):"";
			}
		});
	})

	//to delete the design
	function deleteDesign(id,salesItemId,designId){
		$.ajax({
			type : "POST",
			url : api.DELETE_DESIGN +"?id="+id + "&designId="+designId,
			success : function(response) {
				if(response == true){
				getDesignItemList(salesItemId);
				$.success("Design deleted");
				}else{
					getDesignItemList(salesItemId);
					$.error("PO,Dc or Grn Created");
				}
			},
			complete:function(resp){
				if(resp.status==500){
					$.error("Error occurred with error code : " + resp.responseJSON["errorCode"] + " and error message : "+ resp.responseJSON["errorMessage"])
				}
			},
			error : function(e) {
				console.log(e);
			}
		});
	}

	//delete sales Order
	function deleteSalesOrder(){
	$("#salesTable").on("click", ".deleteButton", function() {
		let $row = $(this).closest("tr");
		// find the id by name: counting cells breaks whenever a column is added
		let salesItemId = $row.find("input[id^=salesItemId]").val();
		if(salesItemId){
			getDesignList(salesItemId, $row);
		}else{
			removeSalesRow($row);
		}
	});
	}

	function removeSalesRow($row){
		$row.remove();
		adjustIndex();
		recalculateTotals();
	}

	// Row code looks elements up by "name + row number", so renumber every one of them.
	function adjustIndex(){
		$('#table-body > tr').each(function (index) {
			$(this).find('[id], [name], [path]').each(function () {
				var $el = $(this);
				$.each(["id", "name", "path"], function (i, attr) {
					var old = $el.attr(attr);
					if (old) {
						$el.attr(attr, attr === "id" ? old.replace(/^([A-Za-z]+)\d+$/, "$1" + index)
							: old.replace(/^items\[\d+\]/, "items[" + index + "]"));
					}
				});
			});
			$(this).find('select.unit.select2-hidden-accessible').select2({ dropdownAutoWidth: true });
		});
	}

	//ajax call to get all the design item list
	function getDesignList(salesItemId, $row){
		$.ajax({
			method :'GET',
			url:api.DESIGN_LIST + "?salesItemId=" + salesItemId,
			success:function(response){
				console.log(response);
				if(response.length>0){
					$.error("design is mapped");
					return false;
				}else{
					bootbox.confirm({
						message: "Do you want to delete?",
						buttons: {
							cancel: {
								label: 'Cancel'
							},
							confirm: {
								label: 'Confirm'
							}
						},
						callback: function (result) {
							if(result){
								deleteSalesItemById(salesItemId, $row);
							}
						}
					});
				}

			},
			complete:function(resp){
				if(resp.status==500){
					$.error("Error occurred with error code : " + resp.responseJSON["errorCode"] + " and error message : "+ resp.responseJSON["errorMessage"])
				}
			},
			error : function(e) {
				console.log(e);
			}
		})
	}


	function deleteSalesItemById(salesItemId, $row){
		$.ajax({
			type : "POST",
			url : api.DELETE_SALESITEM +"?salesItemId="+salesItemId,
			success : function(response) {
				// the row leaves the screen only once the server has deleted the item
				removeSalesRow($row);
				// design buttons are bound by row number, so bind the shifted rows again
				checkForDcExistsBulk($("#table-body input[id^=salesItemId]").map(function(){ return this.value || null; }).get());
				$.success("SalesItem Deleted");
				$("#salesTable").trigger("click");
			},
			complete:function(resp){
				if(resp.status==500){
					$.error("Error occurred with error code : " + resp.responseJSON["errorCode"] + " and error message : "+ resp.responseJSON["errorMessage"])
				}
			},
			error : function(e) {
				if(e.status!=500){ $.error(e.responseText || "Could not delete the item (" + e.status + ")"); }
			}
		});
	}


	function getAmount(){
        $(document).on('change blur','.qty, .amdQty, .unitPrice, .servicePrice, #partyDropDown, .unit',function () {
            /*$(document).on('change','.servicePrice,.deleteButton,#salesTable,#partyDropDown',function () { */
            var index=$(this).closest("tr").index();
            var row=$('#salesTable > tbody  > tr').length;
            if(index == -1){
                index = row-1;
            }
            /*var index ;
             if(rowNum==0){
                 index=0;
             }else{
                 index= rowNum-1;
             }*/
            var parent = $(this).closest('tr');

            var up1 = $("#unitPrice"+index).val();
            up1 = up1.replace(/,/g,"");

            var sp1 = $("#servicePrice"+index).val();
            sp1 = sp1.replace(/,/g,"");

            //calculating total amount((Uprice+Sprice)*Quantity))..
           var lineQty = parseFloat(parent.find('.qty').val());
           if(canEditLockedQty){ var boxQty = parseFloat(parent.find('.amdQty').val()); if(!isNaN(boxQty)){ lineQty = boxQty; } }
           parent.find('.amount').val((lineQty * parseFloat(up1))+(parseFloat(sp1)*lineQty ))
         //  parent.find('.amount').val(parseFloat(parent.find('.qtyInput').val()) * parseFloat(up1))
            $("#unitPrice"+index).val(commaSeparateNumber(up1));
           $("#servicePrice"+index).val(commaSeparateNumber(sp1));
           var apWithCommas = $("#amount"+index).val();
           if(apWithCommas.includes(",")){
               apWithCommas = apWithCommas.replace(/,/g,"");}
           var amountPrice = parseFloat(apWithCommas);
          //$("#amount"+index).val(amountPrice);
            $("#amount"+index).val(commaSeparateNumber(amountPrice));

            /*var ap = $("#amount"+index).val();
            ap = ap.replace(/,/g,"");
            up1 = up1.replace(/,/g,"");*/
            if(parent.find('.amount').val()=="NaN"){
                parent.find('.amount').val("");
            }

           // $("#amount"+index).val(commaSeparateNumber(amountPrice));
          });

    }



	//For displayin first row of on selecting Model Number

	$(document).ready( function () {

		$.each(itemList,function(index,value){
			$("#itemDropDown0").append('<option value='+value.id+'>'+value.model+'</option>');
		});
		getFirstRowsalesOrder();

	});

	function getFirstRowsalesOrder(){
	$(document).on("change", "[id^='itemDropDown']" , function() {

		let index = this.id.replace("itemDropDown","");
		var itemId = $(this).val();
		var item =null;

		$.ajax({
			type : "GET",
			url : api.ITEM_LIST_BYID +"?id="+itemId,
			success : function(response) {
				$("input[name='items[" +index+ "].hsnCode']").val(response.hsnCode);
				$("input[name='items[" +index+ "].modelNo']").val(response.model);
				$("input[name='items[" +index+ "].description']").val(response.itemName);
				$("input[name='items[" +index+ "].unitPrice']").val(response.sellPrice);

			},
			complete:function(resp){
				if(resp.status==500){
					$.error("Error occurred with error code : " + resp.responseJSON["errorCode"] + " and error message : "+ resp.responseJSON["errorMessage"])
				}
			},
			error : function(e) {
				console.log(e);
			}
		});

 	});

	}

	var checkDuplicate=false;
	//on click of save button in sales order open address selection pop-up
	$(document).on("click","#saveSalesOrder",function(e){
		//if(salesOrderObj==""){
		submitFormValidation(e);
		//}
		$("#billingAddressContent").empty();
		$("#clientsDropdown").empty()
		var partyId=$("#partyDropDown").val();
		var clientPoDate=$("#clientPoDate").val();
		var clientPoNumber=$("#clientPoNumber").val();
		var inputs=$("#salesTable >tbody>tr>td").find("input").hasClass("border-color");
		var selects=$("#salesTable >tbody>tr>td").find("select").hasClass("border-color");
		if(inputs== false && selects==false ){
			if(partyId!=""&& checkDuplicate==false){
				if(clientPoDate!="" && checkDuplicate==false){
					if(clientPoNumber!="" && checkDuplicate==false){
							soShowStep(1); $("#soAddressSlectionPopup").modal("show");

						 getBillingAddressTermsAndCondition(partyId);
						 getAllPartyList();
						 getUserList();
					}
				}
			}
		}


	});

	//on change of client dropdown in popup populate shipping address dropdown
	$(document).on("change","#clientsDropdown",function(){
		var clientId=$(this).val();
		/***To reset the shipping address on change of client value as null**/
		if (clientId == ""|| clientId==null ||clientId==undefined) {
			$("#shippingAddressDropdown").val('').change();
			$("#shippingAddressDropdown").empty();
			$("#shippingAddressDropdown").append('<option value="" selected>Select Shipping Address</option>')
		}
		else {
			getShippingAddressListByClientId(clientId);
		}
	})

	//on change of billing client dropdown in popup populate billing address dropdown
	$(document).on("change","#billingClientsDropdown",function(){
		var billingClientId=$(this).val();
		/***To reset the billing address on change of billing client value as null**/
		if (billingClientId == ""|| billingClientId==null ||billingClientId==undefined) {
			$("#billingAddressDropdown").val('').change();
			$("#billingAddressDropdown").empty();
			$("#billingAddressDropdown").append('<option value="" selected>Select Billing Address</option>')
		}
		else {
			getBillingAddressListByClientId(billingClientId);
		}
	})

	//use already-loaded customerPartyList to populate clients dropdown (no AJAX needed)
	function getAllPartyList(){
	 	$('#clientsDropdown').empty();
	 	$('#billingClientsDropdown').empty();
	 	$.each(customerPartyList, function( key, value ) {
	 		  $('#clientsDropdown').append('<option value='+value.id+'>'+value.partyName+'</option>');
	 		  $('#billingClientsDropdown').append('<option value='+value.id+'>'+value.partyName+'</option>');
	 		});
	 	if(salesOrderObj!=""){

				$("#clientsDropdown").val(salesOrderObj.shippingAddress);
				$('#clientsDropdown').select2(salesOrderObj, {id: salesOrderObj.shippingAddress, a_key:salesOrderObj.shippingAddress});
				getShippingAddressListByClientId(salesOrderObj.shippingAddress);
				$("#billingClientsDropdown").val(salesOrderObj.billingAddress);
				$('#billingClientsDropdown').select2(salesOrderObj, {id: salesOrderObj.billingAddress, a_key:salesOrderObj.billingAddress});
				getBillingAddressListByClientId(salesOrderObj.billingAddress);
				var projectClosureDate=salesOrderObj.projectClosureDate;
				if(projectClosureDate==null){
					$("#projectClosureDate").val("");
				}else{
					projectClosureDate=new Date(projectClosureDate);
					projectClosureDate=projectClosureDate.toLocaleDateString();
					var projectClosureDateFormat = projectClosureDate.split("/"); //split date by "/"
					projectClosureDate=projectClosureDateFormat[1]+"-"+projectClosureDateFormat[0]+"-"+projectClosureDateFormat[2]; //change the format to dd/mm/yyyy to display in view page
					$("#projectClosureDate").val(projectClosureDate);
				}
				$("#regionDropdown").val(salesOrderObj.region);
				$('#regionDropdown').select2(salesOrderObj, {id: salesOrderObj.region, a_key:salesOrderObj.region});
				$("#respPersonDropdown").val(salesOrderObj.responsiblePerson);
				$('#respPersonDropdown').select2(salesOrderObj, {id: salesOrderObj.responsiblePerson, a_key:salesOrderObj.responsiblePerson});
				$("#modeOfPaymentDropdown").val(salesOrderObj.modeOfPayment);
				$('#modeOfPaymentDropdown').select2(salesOrderObj, {id: salesOrderObj.modeOfPayment, a_key:salesOrderObj.modeOfPayment});
				$("#jurisdictionDropdown").val(salesOrderObj.jurisdiction);
				$('#jurisdictionDropdown').select2(salesOrderObj, {id: salesOrderObj.jurisdiction, a_key:salesOrderObj.jurisdiction});
				$("#freightDropdown").val(salesOrderObj.freight);
				$('#freightDropdown').select2(salesOrderObj, {id: salesOrderObj.freight, a_key:salesOrderObj.freight});
				$("#deliveryDropdown").val(salesOrderObj.delivery);
				$('#deliveryDropdown').select2(salesOrderObj, {id: salesOrderObj.delivery, a_key:salesOrderObj.delivery});
				$("#warrantyDropdown").val(salesOrderObj.warranty);
				$('#warrantyDropdown').select2(salesOrderObj, {id: salesOrderObj.warranty, a_key:salesOrderObj.warranty});
				$("#otherTermsAndConditions").val(salesOrderObj.otherTermsAndConditions || ""); ptLoadFor(salesOrderObj.id);


			}else{
				$("#clientsDropdown").val('').trigger('change');
			}
	}

	var billingAddressObj;
	//ajax call to get all the party Address list by partyId and populate billing Address Dropdown
	function getBillingAddressListByClientId(billingClientId){
		$.ajax({
			method :'GET',
			url:api.GET_SO_ADDRESS+"?partyId="+billingClientId,
			success:function(response){
				console.log(response);
				billingAddressObj=response;
		 	   //populate main party address for billing address dropdown.
				   $("#billingAddressDropdown").empty();
				   var billingMainPartyAddress = response.mainParty.addr1;
					billingMainPartyAddress = billingMainPartyAddress.split(' ');
					$("#billingClientsDropdown").val(response.mainParty.id);
					$('#billingClientsDropdown').select2(response.mainParty, {id: response.mainParty.id, a_key:response.mainParty.id});
					if (billingMainPartyAddress.length > 100) {
						billingMainPartyAddress.splice(100);
					}
					billingMainPartyAddress = billingMainPartyAddress.join(' ');
					var length = $.trim(billingMainPartyAddress).length;
					if (length > 50) {
						billingMainPartyAddress = $.trim(billingMainPartyAddress).substring(0, 50) + "....";
					}
			       $("#billingAddressDropdown").append('<option value=' + response.mainParty.id + '>' + billingMainPartyAddress + '</option>');
			       $("#billingAddressPartyId").val(response.mainParty.id)


		 	   //populate other alternative addresses for billing address dropdown.
		 	   var alternateAddressArr = response.addresses;
		           for(var i=0; i< alternateAddressArr.length; i++){
		      	  $("#billingAddressDropdown").append(new Option(alternateAddressArr[i].addr1, alternateAddressArr[i].id));
		           }
		           

		         //Restore saved billing address when editing
if(salesOrderObj!="" && salesOrderObj.billingAddress && $("#billingAddressDropdown option[value='"+salesOrderObj.billingAddress+"']").length){
	$("#billingAddressDropdown").val(salesOrderObj.billingAddress);
}
//Display auto selected address
$("#billingAddressDropdown").change();
if(salesOrderObj!=""){
	$("#billingClientsDropdown,#billingAddressDropdown").prop("disabled",true);
}

			},
			complete:function(resp){
				if(resp.status==500){
					$.error("Error occurred with error code : " + resp.responseJSON["errorCode"] + " and error message : "+ resp.responseJSON["errorMessage"])
				}
			},
			error : function(e) {
				console.log(e);
			}
	  });
	}

	var shippingAddressObj;
	//ajax call to get all the party Address list by partyId and populate shipping Address Dropdown
	function getShippingAddressListByClientId(clientId){
		$.ajax({
			method :'GET',
			url:api.GET_SO_ADDRESS+"?partyId="+clientId,
			success:function(response){
				console.log(response);
				shippingAddressObj=response;
		 	   //populate main party address for billing address dropdown.
				   $("#shippingAddressDropdown").empty();
				   var shiipingMainPartyAddress = response.shippingAddr.addr1;
					shiipingMainPartyAddress = shiipingMainPartyAddress.split(' ');
					$("#clientsDropdown").val(response.mainParty.id);
					$('#clientsDropdown').select2(response.mainParty, {id: response.mainParty.id, a_key:response.mainParty.id});
					if (shiipingMainPartyAddress.length > 100) {
						shiipingMainPartyAddress.splice(100);
					}
					shiipingMainPartyAddress = shiipingMainPartyAddress.join(' ');
					var length = $.trim(shiipingMainPartyAddress).length;
					if (length > 50) {
						shiipingMainPartyAddress = $.trim(shiipingMainPartyAddress).substring(0, 50) + "....";
					}
			       $("#shippingAddressDropdown").append('<option value=' + response.shippingAddr.id + '>' + shiipingMainPartyAddress + '</option>');
			       $("#shippingAddressPartyId").val(response.shippingAddr.id)

			       if(response.shippingAddr.id!=response.mainParty.id){
                    $("#shippingAddressDropdown").append(new Option(response.mainParty.addr1, response.mainParty.id));
			       }
		 	   //populate other alternative addresses for billing address dropdown.
		 	   var alternateAddressArr = response.addresses;
		           for(var i=0; i< alternateAddressArr.length; i++){
		      	  $("#shippingAddressDropdown").append(new Option(alternateAddressArr[i].addr1, alternateAddressArr[i].id));
		           }

		           //Display auto selected address
		           //Restore saved shipping address when editing
if(salesOrderObj!="" && salesOrderObj.shippingAddress && $("#shippingAddressDropdown option[value='"+salesOrderObj.shippingAddress+"']").length){
	$("#shippingAddressDropdown").val(salesOrderObj.shippingAddress);
	$("#shippingAddressPartyId").val(salesOrderObj.shippingAddress);
}
//Display auto selected address
$("#shippingAddressDropdown").change();

			},
			complete:function(resp){
				if(resp.status==500){
					$.error("Error occurred with error code : " + resp.responseJSON["errorCode"] + " and error message : "+ resp.responseJSON["errorMessage"])
				}
			},
			error : function(e) {
				console.log(e);
			}
		})
	}

	$(document).on("change","#shippingAddressDropdown",function(){
		 var addressId = $(this).val();
		   if (addressId == "") {

		  }
		else {
		   $("#shippingAddressContent").empty();

		   if(addressId == shippingAddressObj.mainParty.id) {

			var addr2=shippingAddressObj.mainParty.addr2;
			if(addr2==null || addr2 == undefined) {
				addr2=' ';
				}

			var pincode = shippingAddressObj.mainParty.pin;
			if(pincode==null || pincode == undefined){
				pincode = ' ';
			}
			$("#shippingAddressContent").append(
			       			"<span class=''>"+shippingAddressObj.mainParty.partyName+" ,</span>" +
			       			"<span class=''>"+shippingAddressObj.mainParty.addr1+" ,</span>" +
			       			"<span class=''>"+addr2+"</span>" +
			       			"<span class=''>"+shippingAddressObj.mainParty.party_city.name+" ,</span>"+
			       			"<span class=''>"+shippingAddressObj.mainParty.party_city.state.name+" ,</span>"+
			       			"<span class=''>"+shippingAddressObj.mainParty.party_city.state.country.name+" -</span>"+
			       			"<span class=''>"+pincode+" </span>");
		   }else {
			   var alternateAddressArr = shippingAddressObj.addresses;
		          for(var i=0; i< alternateAddressArr.length; i++){
		     	  if(addressId == alternateAddressArr[i].id) {
		     		  var addr2=alternateAddressArr[i].addr2;
		     			if(addr2==null || addr2 == undefined) {
		     				addr2=' ';
		     				}


		     			var altpincode = alternateAddressArr[i].pin;
		     			if(altpincode==null || altpincode == undefined){
		     				altpincode = '';
		     			}
		     	  $("#shippingAddressContent").append(
			       			"<span class=''>"+shippingAddressObj.mainParty.partyName+" ,</span>" +
			       			"<span class=''>"+alternateAddressArr[i].addr1+" ,</span>" +
			       			"<span class=''>"+alternateAddressArr[i].addr2+" ,</span>" +
			       			"<span class=''>"+alternateAddressArr[i].partyaddr_city.name+" ,</span>"+
			       			"<span class=''>"+alternateAddressArr[i].partyaddr_city.state.name+" ,</span>"+
			       			"<span class=''>"+alternateAddressArr[i].partyaddr_city.state.country.name+" -</span>"+
			       			"<span class=''>"+altpincode+" </span>");
		     	  }
		          }
		   }
		}
	});

	//on change of biling address dropdown display full address below dropdown.
	$(document).on("change","#billingAddressDropdown",function(){
		   var addressId = $(this).val();
		   $("#billingAddressContent").empty();

		   if(addressId == addressObj.mainParty.id) {

			var addr2=addressObj.mainParty.addr2;
			if(addr2==null || addr2 == undefined) {
				addr2=' ';
				}

			var pincode = addressObj.mainParty.pin;
			if(pincode==null || pincode == undefined){
				pincode = '';
			}

			$("#billingAddressContent").append(
			       			"<span class=''>"+addressObj.mainParty.partyName+" ,</span>" +
			       			"<span class=''>"+addressObj.mainParty.addr1+" ,</span>" +
			       			"<span class=''>"+addr2+"</span>" +
			       			"<span class=''>"+addressObj.mainParty.party_city.name+" ,</span>"+
			       			"<span class=''>"+addressObj.mainParty.party_city.state.name+" ,</span>"+
			       			"<span class=''>"+addressObj.mainParty.party_city.state.country.name+" -</span>"+
			       			"<span class=''>"+pincode+" </span>");
		   }else {
			   var alternateAddressArr = addressObj.addresses;
		          for(var i=0; i< alternateAddressArr.length; i++){
		     	  if(addressId == alternateAddressArr[i].id) {
		     		  var addr2=alternateAddressArr[i].addr2;
		     			if(addr2==null || addr2 == undefined) {
		     				addr2=' ';
		     				}

		     			var altpincode = alternateAddressArr[i].pin;
		     			if(altpincode==null || altpincode == undefined){
		     				altpincode = '';
		     			}
		     	  $("#billingAddressContent").append(
			       			"<span class=''>"+addressObj.mainParty.partyName+" ,</span>" +
			       			"<span class=''>"+alternateAddressArr[i].addr1+" ,</span>" +
			       			"<span class=''>"+alternateAddressArr[i].addr2+" ,</span>" +
			       			"<span class=''>"+alternateAddressArr[i].partyaddr_city.name+" ,</span>"+
			       			"<span class=''>"+alternateAddressArr[i].partyaddr_city.state.name+" ,</span>"+
			       			"<span class=''>"+alternateAddressArr[i].partyaddr_city.state.country.name+" -</span>"+
			       			"<span class=''>"+altpincode+" </span>");
		     	  }
		          }
		   }
		});
	function getUserList(){
		$.ajax({
		    Type:'GET',
		    url : api.USER_LIST,
		    dataType:'json',
		    success  : function(response){

				$("#respPersonDropdown option:not(:first)").remove();
		 	$.each(response, function( key, value ) {

					$('#respPersonDropdown').append('<option value=' + value.id + '>' + value.username + '</option>');
		 		});
		    },
			complete:function(resp){
				if(resp.status==500){
					$.error("Error occurred with error code : " + resp.responseJSON["errorCode"] + " and error message : "+ resp.responseJSON["errorMessage"])
				}
			},
			error : function(e) {
				console.log(e);
			}
		  });
	}


	var addressObj;
	//ajax call to get terms and condition
	function getBillingAddressTermsAndCondition(partyId){
	    $.ajax({
	       url:api.GET_SO_ADDRESS+"?partyId="+partyId,
	       type:'GET',
	       success:function(response) {

	 	   addressObj = response;

	 	   //populate main party address for billing address dropdown.
			   $("#billingAddressDropdown").empty();
			   var billingMainAddress = response.mainParty.addr1;

			   billingMainAddress = billingMainAddress.split(' ');
			   if (billingMainAddress.length > 100) {
				   billingMainAddress.splice(100);
			   }
			   billingMainAddress = billingMainAddress.join(' ');
			   var length = $.trim(billingMainAddress).length;
			   if (length > 50) {
				   billingMainAddress = $.trim(billingMainAddress).substring(0, 50) + "....";
			   }

			   $("#billingAddressDropdown").append('<option value=' + response.mainParty.id + '>' + billingMainAddress + '</option>');


	 	   //populate other alternative addresses for billing address dropdown.
	 	   var alternateAddressArr = response.addresses;
	           for(var i=0; i< alternateAddressArr.length; i++){
	      	  $("#billingAddressDropdown").append(new Option(alternateAddressArr[i].addr1, alternateAddressArr[i].id));
	           }

	           //Display auto selected address
	           $("#billingAddressDropdown").change();

	          //Populate mode of payment drop downs
	          var modeOfPaymentArr = response.modeOfPayment.split('$$');
	          var modeOfPaymentArr1 = response.modeOfPayment.split('&&');
	          $("#modeOfPaymentDropdown").empty();
	          var str =  modeOfPaymentArr[modeOfPaymentArr.length -1 ].split('&&')[0];
	          var str1 =  modeOfPaymentArr1[modeOfPaymentArr1.length -1 ];//This contains "days PDC from the date of delivery"
	          for(var i=0; i< modeOfPaymentArr.length-1; i++){
	     	  if(i==0) {
	     		  $("#modeOfPaymentDropdown").append(new Option(modeOfPaymentArr[i], modeOfPaymentArr[i]));
	     	  }else{
	     		  $("#modeOfPaymentDropdown").append(new Option(modeOfPaymentArr[i]+' '+str, modeOfPaymentArr[i]+' '+str));
	     	  }
	          }
	          $("#modeOfPaymentDropdown").append(new Option(str1, str1));

	          //Populate jurisdictionDropdown drop downs
	          var jursidictionArr = response.jurisdiction.split('$$');
	          $("#jurisdictionDropdown").empty();
	          $("#regionDropdown").empty();
	          for(var i=0; i< jursidictionArr.length; i++){
	     	  $("#jurisdictionDropdown").append(new Option(jursidictionArr[i], jursidictionArr[i]));
	     	  $("#regionDropdown").append(new Option(jursidictionArr[i], jursidictionArr[i]));
	          }

	          //Populate frieght drop downs
	          var frieghtArr = response.frieght.split('$$');
	          $("#freightDropdown").empty();
	          for(var i=0; i< frieghtArr.length; i++){
	     	  $("#freightDropdown").append(new Option(frieghtArr[i], frieghtArr[i]));
	          }

	        //Populate delivery drop downs
	          var deliveryArr = response.delivery.split('$$');
	          $("#deliveryDropdown").empty();
	          for(var i=0; i< deliveryArr.length -1 ; i++){
	     	  var val;
	     	  if(i  == 0 ){
	     		  val = deliveryArr[i];

	     	  }else {
	     		  val = deliveryArr[i]+' '+deliveryArr[deliveryArr.length -1];
	     	  }
	     	  $("#deliveryDropdown").append(new Option(val, val));
	          }

	        //Populate warranty drop downs
	          var warrantyArr = response.warranty.split('$$');
	          var strMonths =  warrantyArr[warrantyArr.length -1 ]; //This contains "months"
	          $("#warrantyDropdown").empty();
	          for(var i=0; i< warrantyArr.length -1; i++){
	     	  $("#warrantyDropdown").append(new Option(warrantyArr[i]+' '+strMonths, warrantyArr[i]+' '+strMonths));
	          }
	          isDirty = false;
	        },
			complete:function(resp){
				if(resp.status==500){
					$.error("Error occurred with error code : " + resp.responseJSON["errorCode"] + " and error message : "+ resp.responseJSON["errorMessage"])
				}
			},
			error : function(e) {
				console.log(e);
			}
	       })
	 }

	//on click of save button in popup set shipping address billing address and other T&D values to hidden field and submit form with those values
	$(document).on("click","#saveSoBtn",function(e){
		if(!ptValid()){ $.error("Payment terms must total 100% and a payment period must be selected"); e.preventDefault(); return; }

		$('#salesTable > tbody  > tr > td > select.unit').each(function (index, input) {
			$("#salesTable >tbody").find("tr:eq("+index+")").find("input,select,button").attr("disabled",false);
		});

		var shippingAddress = $("#shippingAddressDropdown").val();
		var billingAddress = $("#billingAddressDropdown").val();
		var otherTAndC=$("#otherTermsAndConditions").val() || ""; // free-text field kept as-is (box removed)
		$("#paymentTerms").val(ptSerialize());
		var modeOfPayment = $("#modeOfPaymentDropdown").val();
		var jurisdiction = $("#jurisdictionDropdown").val();
		var freight = $("#freightDropdown").val();
		var delivery = $("#deliveryDropdown").val();
		var warranty = $("#warrantyDropdown").val();
		var clientPo=$("#clientPoNumber").val();
		var region = $("#regionDropdown").val();
		var respPerson = $("#respPersonDropdown").val();
		var clientPoDate=$("#clientPoDate,#poDateVal").val(); //display value in dd/mm/yyyy format
		var clientPoFormat=clientPoDate.split("-"); //split date by "/"
		clientPoDate= clientPoFormat[1]+"/"+clientPoFormat[0]+"/"+clientPoFormat[2]; //change the format to mm/dd/yyyy to work in next step
		clientPoDate=new Date(clientPoDate);
		clientPoDate=clientPoDate.toDateString();


		var projectClosureDate=$("#projectClosureDate").val(); //display value in dd/mm/yyyy format
		var projectClosureDateFormat=projectClosureDate.split("-"); //split date by "/"
		projectClosureDate= projectClosureDateFormat[1]+"/"+projectClosureDateFormat[0]+"/"+projectClosureDateFormat[2]; //change the format to mm/dd/yyyy to work in next step
		projectClosureDate=new Date(projectClosureDate);
		projectClosureDate=projectClosureDate.toLocaleDateString();
		$("#closureDate").val(projectClosureDate);
		$("#region").val(region);
		$("#responsiblePerson").val(respPerson);
		$("#clientPo").val(clientPo);
		$("#poDate").val(clientPoDate);
		$("#shippingAddress").val(shippingAddress);
		$("#billingAddress").val(billingAddress);
		$("#modeOfPayment").val(modeOfPayment);
		$("#jurisdiction").val(jurisdiction);
		$("#freight").val(freight);
		$("#delivery").val(delivery);
		$("#warranty").val(warranty);
		$("#otherTermsAndConditions").val(otherTAndC);
		if(shippingAddress=="" || shippingAddress==undefined){
			$.error("Please select shipping address");
			e.preventDefault();
		}

		isDirty = false;
		$('#salesOrderForm1').submit();
		$(this).attr('disabled', 'disabled');
		$('input:not(:button,:submit),textarea,select').off('change.reEnableSaveSo').on('change.reEnableSaveSo', function () {
			$("#saveSoBtn").attr('disabled', false);
		});
	})
	//mandatory  validation for qty,description, unitprice and amount on submit of form
	$(document).on('submit', '#salesOrderForm1', function(e) {
		$("#taxDropDown").attr("disabled",false);
		submitFormValidation(e);
		if(!e.isDefaultPrevented() && $("#openedState").val()
				&& changedByOthers("salesOrder/changed", $("#soId").val(), $(this).find("input[name$='.id'][name^='items']"))){
			e.preventDefault();
			return;
		}
		isDirty = false;
		// With a PDF attached, PO number / party / amount must match its text before the SO is saved.
		var pdfEl = $("#clientPoFile")[0];
		if(!e.isDefaultPrevented() && pdfEl && pdfEl.files.length > 0 && !window.clientPoPdfVerified){
			e.preventDefault();
			var fd = new FormData();
			fd.append("file", pdfEl.files[0]);
			fd.append("poNumber", $("#clientPo").val() || "");
			fd.append("soId", $("#soId").val() || "");
			fd.append("partyId", $("#party").val() || $("#partyDropDown").val() || "");
			fd.append("total", String($("#total").val()).replace(/,/g,"") || 0);
			fd.append("grandTotal", String($("#grandTotal").val()).replace(/,/g,"") || 0);
			var form = this;
			$.ajax({url: api.CLIENT_PO_VERIFY, type: 'POST', data: fd, processData: false, contentType: false,
				success: function(res){
						var errs = res && res.errors;
						var d = res && res.discrepancy;
						if(d && !(errs && errs.length)){
							// Only the amount differs: show both values; OK proceeds and mails the configured people.
							var fmt = function(n){ return Number(n).toLocaleString('en-IN', {minimumFractionDigits: 2, maximumFractionDigits: 2}); };
							bootbox.confirm({
								title: "Amount mismatch",
								closeButton: false,
								size: "small",
								message: "<table class='table table-sm table-bordered mb-3' style='table-layout:fixed;width:100%;margin-bottom:12px;'>"
									+ "<colgroup><col style='width:55%'><col style='width:45%'></colgroup>"
									+ "<tr><td style='vertical-align:middle;'>Amount in PDF</td><td style='text-align:right;white-space:nowrap;'><b>" + fmt(d.pdfAmount) + "</b></td></tr>"
									+ "<tr><td style='vertical-align:middle;'>SO total (excl. GST)</td><td style='text-align:right;white-space:nowrap;'><b>" + fmt(d.soTotal) + "</b></td></tr>"
									+ "<tr><td style='vertical-align:middle;'>SO grand total (with GST)</td><td style='text-align:right;white-space:nowrap;'><b>" + fmt(d.soGrandTotal) + "</b></td></tr>"
									+ "</table><div style='text-align:left;'>Do you want to proceed? A mail will be sent to the configured person(s).</div>",
								buttons: {confirm: {label: "OK, proceed"}, cancel: {label: "Cancel"}},
								callback: function(ok){
									if(ok){
										$("<input type='hidden' name='amountDiscrepancyAck' value='true'>").appendTo(form);
										window.clientPoPdfVerified = true;
										form.submit();
									}else{
										$("#saveSoBtn").attr('disabled', false);
									}
								}
							});
							return;
						}
					if(errs && errs.length){
						errs.forEach(function(m){ $.error(m); });
						$("#clientPoFile").addClass('border-color');
						$("#saveSoBtn").attr('disabled', false);
					}else{
						window.clientPoPdfVerified = true;
						form.submit();
					}
				},
				error: function(){
					$.error("Could not verify the Client PO PDF. Please try again.");
					$("#saveSoBtn").attr('disabled', false);
				}
			});
			return;
		}
		/* $("#saveSoBtn", this)
	     .attr('disabled', 'disabled');
		 return true;
		*/

	});
	function submitFormValidation(e){
		let partyValue=$('#partyDropDown option:selected').val();
		if( partyValue== ""){
			e.preventDefault(e);
			$.error("Plaese select the party before submitting ");
			$("#partyDropDown").addClass('border-color');
		}
		var clientPoNumber=$("#clientPo").val();
		if(salesOrderObj==""){

		if(clientPoNumber == "" || clientPoNumber == null || clientPoNumber == undefined){
            e.preventDefault(e);
			$.error("Plaese enter client PO Number ");
			$("#clientPoNumber").addClass('border-color');
		}
		$('input').off('change.clrPoNum').on('change.clrPoNum', function(){
				$("#clientPoNumber").removeClass('border-color');
		})

		var clientPoDate=$("#poDate").val();
		if(clientPoDate == "" || clientPoDate == null || clientPoDate == undefined){
            e.preventDefault(e);
			$.error("Plaese enter client PO Date ");
			$("#clientPoDate").addClass('border-color');
			checkDuplicate=true;
		}
		var clientPoFileEl = $("#clientPoFile")[0];
			var clientPoFileAttached = clientPoFileEl && clientPoFileEl.files && clientPoFileEl.files.length > 0;
			if(!isNonBillablePo(clientPoNumber) && !clientPoFileAttached){
				e.preventDefault(e);
				$.error("Please attach the Client PO PDF (not required for Non Billable)");
				$("#clientPoFile").addClass('border-color');
			}
			$('input').off('change.clrPoFile').on('change.clrPoFile', function(){
				$("#clientPoFile").removeClass('border-color');
			})
			$('input').off('change.clrPoDate').on('change.clrPoDate', function(){
				$("#clientPoDate").removeClass('border-color');
				checkDuplicate=false;
		})
		}
		var shippingAddress=$("#shippingAddress").val();
		if(shippingAddress=="" || shippingAddress==undefined){
			e.preventDefault();
		}

		$('#salesTable > tbody  > tr > td > input.qty').each(function(index, input) {
			var qty = $("#qty"+index).val();
			let row=index+1
			if(qty==undefined || qty==""){
				$.error("Please enter the quantity at row " +row);
				 $("#qty"+index).addClass('border-color');
		        e.preventDefault(e);
			}
			$('input').change(function(){
				$("#qty"+index).removeClass('border-color');
			})
		});
		$('#salesTable > tbody  > tr > td > input.description').each(function(index, input) {
            let row=index+1
			var description = $("#description"+index).val();
			if(description == "" || description==undefined){
				$.error("Please enter the description at row " +row);
				 $("#description"+index).addClass('border-color');
		        e.preventDefault(e);
			}
			$('input').change(function(){
				$("#description"+index).removeClass('border-color');
			})
		});
		$('#salesTable > tbody  > tr > td > input.unitPrice').each(function(index, input) {
			let row=index+1
			var unitPrice = $("#unitPrice"+index).val();
			unitPrice = unitPrice.replace(/,/g,"");
			$("#unitPrice"+index).val(unitPrice);
			var amount = $("#amount"+index).val();
			amount = amount.replace(/,/g,"");
			 $("#amount"+index).val(amount);

			 var total = $("#total").val();
			 total = total.replace(/,/g,"");
			 $("#total").val(total);

			 var gst = $("#gst").val();
			 gst = gst.replace(/,/g,"");
			 $("#gst").val(gst);

			 var grandTotal = $("#grandTotal").val();
			 grandTotal = grandTotal.replace(/,/g,"");
			 $("#grandTotal").val(grandTotal);


		});

		$('#salesTable > tbody  > tr > td > input.servicePrice').each(function(index, input) {
			let row=index+1
			var servicePrice = $("#servicePrice"+index).val();
			servicePrice = servicePrice.replace(/,/g,"");
			$("#servicePrice"+index).val(servicePrice);
			var unitPrice = $("#unitPrice"+index).val();
			var unitName=$("#unit"+index).find("option:selected").text()
			if(unitName!="Heading"){
				if(servicePrice==0 && unitPrice==0){
					 $("#unitPrice"+index).addClass('border-color');
					 $("#servicePrice"+index).addClass('border-color');
						e.preventDefault(e);
		     	$.error("Please enter price more than 0 at row "+ row);
				}
			}
			$('input').change(function(){
				$("#unitPrice"+index).removeClass('border-color');
				$("#servicePrice"+index).removeClass('border-color');
			})

		});
	/*	$('#salesTable > tbody  > tr > td > input.qty').each(function(index, input) {
			let row=index+1
	        var qtyValue = this.value;
			var digits= new RegExp(/^[0-9]+$/);
			var qtyValueInt=parseInt(qtyValue);
			var floatNum= new RegExp(/^[+-]?\d+(\.\d+)?$/);
	        //if (qtyValue.match(digits)||qtyValue.match(floatNum)||qtyValue=="") {
			if (qtyValue.match(digits)||qtyValue=="") {
				if(qtyValueInt<=2147483647){

				}else{
					 $("#qty"+index).addClass('border-color');
						e.preventDefault(e);
		     	$.error("Qty limit exceeded at row "+ row);
				}

			}else{
				 $("#qty"+index).addClass('border-color');
					e.preventDefault(e);
	     	$.error("only digits are allowed for qty at row "+ row);
			}
			$('input').change(function(){
				$("#qty"+index).removeClass('border-color');
			})
	    });*/

		$('#salesTable > tbody  > tr > td > input.qty').each(function(index, input) {
			let row=index+1
	        var qtyValue = this.value;
			var qtyValueInt=parseInt(qtyValue);
			var floatNum= new RegExp(/^[+-]?\d+(\.\d+)?$/);
	        //if (qtyValue.match(digits)||qtyValue.match(floatNum)||qtyValue=="") {
				if(qtyValueInt<=2147483647){

				}else{
					 $("#qty"+index).addClass('border-color');
						e.preventDefault(e);
		     	$.error("Qty limit exceeded at row "+ row);
				}


			$('input').change(function(){
				$("#qty"+index).removeClass('border-color');
			})
	    });


		$('#salesTable > tbody  > tr > td > input.amount').each(function(index, input) {
			let row=index+1
			var amount = $("#amount"+index).val();
			if(amount==undefined || amount== ""||amount=="NaN"){
				 $("#amount"+index).addClass('border-color');
				 $.error("Please enter amount at row "+ row);
				e.preventDefault(e);
			}
			$('input').change(function(){
				$("#amount"+index).removeClass('border-color');
			})
		});
		$('#salesTable > tbody  > tr > td > select.unit').each(function(index, input) {
			let row=index+1
			var unit = $("#unit"+index).val();
			if(unit == "" || unit==undefined){
				$.error("Please enter the unit at row " +row);
				$("#unit"+index).addClass('border-color');
		        e.preventDefault(e);
			}
			$('select').change(function(){
					$("#unit"+index).removeClass('border-color');
			})

		});
		//if(salesOrderObj==""){
		//checck for duplicate validation of client po number
		if(clientPoNumber!=""){
		$.each(salesOrderList,function(index,value){
			if(clientPoNumber.trim() == value.clientPoNumber.trim() && salesOrderObj.id!=value.id){
				$.error("Client PO Number already exist");
				$("#clientPoNumber,#clientPo").addClass('border-color');
				checkDuplicate=true;
			e.preventDefault(e);
			return false;

		}else{
			checkDuplicate=false;
			$("#clientPoNumber,#clientPo").removeClass('border-color');
		}
		});
		}else{
			//$("#clientPoNumber,#clientPo").removeClass('border-color');
		}

//	}
	}


	 //Reset form
	 $(document).on("click", "#resetSalesOrder" , function() {
		 $("#salesOrderForm1")[0].reset();
		 $(".unit ").val("").trigger('change');
   });


	 function commaSeparateNumber(val){
		 var x=val;
		 //x = x.replace(",","");
		 x=x.toString();
		 x = x.replace(/,/g,"");
		 var afterPoint = '';
		 if(x.indexOf('.') > 0)
		    afterPoint = x.substring(x.indexOf('.'),x.length);
		 x = Math.floor(x);
		 x=x.toString();
		 var lastThree = x.substring(x.length-3);
		 var otherNumbers = x.substring(0,x.length-3);
		 if(otherNumbers != '')
		     lastThree = ',' + lastThree;
		 var res = otherNumbers.replace(/\B(?=(\d{2})+(?!\d))/g, ",") + lastThree + afterPoint;
		 return res;

		 }

	 function recalculateTotals(){
		 var sum=0;
	    $('.amount').each(function(index,value) {
	 	var c = $("#amount"+index).val();
	 	c = c.replace(/,/g,"");
	 	var amount=parseFloat(c);
		    sum+=amount;
		    });
	    var sumWithComma = commaSeparateNumber(sum);
	    $(".total").attr("value", sumWithComma);
	    $("#total").val(sumWithComma);
	    var gst=0;
	    var partyId=$("#partyDropDown option:selected").val();
	    var gstValue = $("#taxDropDown").val();
	    var gstRateValue = gstValue/100;
	    if(partyId!="C1143"){
	      gst=gstRateValue*sum;
	      gst = Math.round(gst * 100) / 100;
	      var gstWithComma = commaSeparateNumber(gst);
	      $(".gst").attr("value", gstWithComma);
	      $("#gst").val(gstWithComma);
	    }else{
	 	gst=0;
	    }
	    var grandTotal=sum+gst;
	    grandTotal = Math.round(grandTotal * 100) / 100;
	    grandTotal=commaSeparateNumber(grandTotal);
	    $(".grandTotal").attr("value", grandTotal);
	    $("#grandTotal").val(grandTotal);
	    toggleExpandAllHeader();
	 }

	 $(document).on('change blur','.qty,.unitPrice,.servicePrice,#partyDropDown',function () {
		 recalculateTotals();
	  });

	 $(document).on('change', '#taxDropDown',function () {
		 var gstValue = $("#taxDropDown").val();
		 $("#gstrate").html("GST @ "+gstValue+"%");
		 recalculateTotals();
		 });
		 // ==================== MASTER CHECKBOX FUNCTIONALITY ====================
		 // Master checkbox to toggle all description expansions
		 $(document).on('change', '#masterToggleBrief', function() {
		     var isChecked = $(this).prop('checked');

		     // Check/uncheck all row checkboxes
		     $('.toggleBrief').each(function() {
		         $(this).prop('checked', isChecked);

		         // Get index
		         var index = $(this).closest("tr").index();
		         let inputText = $("input[name='items[\" +index+ \"].description']").val();

		         if(isChecked) {
		             $("#descriptionDiv"+index).addClass('CellComment');
		             $("#descriptionDiv"+index).html(inputText).show();
		             $('#descriptionDiv'+index).css('display','block');
		         } else {
		             $("#descriptionDiv"+index).addClass('CellComment');
		             $("#descriptionDiv"+index).html(inputText).hide();
		         }
		     });
		 });

		 // Update master checkbox when individual checkboxes change
		 $(document).on('change', '.toggleBrief', function() {
		     var totalCheckboxes = $('.toggleBrief').length;
		     var checkedCheckboxes = $('.toggleBrief:checked').length;

		     // If all are checked, check master
		     if (totalCheckboxes > 0 && checkedCheckboxes === totalCheckboxes) {
		         $('#masterToggleBrief').prop('checked', true);
		     } else {
		         $('#masterToggleBrief').prop('checked', false);
		     }
		 });

// ==================== EXPAND ALL HEADER VISIBILITY FUNCTIONS ====================
// Function to check if table has meaningful data and show/hide expand all header
function toggleExpandAllHeader() {
	var hasData = false;

	// Check if there are any rows with data (excluding the first empty row)
	$('#salesTable tbody tr').each(function(index) {
		var description = $(this).find('.description').val();
		var qty = $(this).find('.qty').val();
		var unitPrice = $(this).find('.unitPrice').val();
		var servicePrice = $(this).find('.servicePrice').val();

		// Consider row has data if any of these fields have meaningful values
		if ((description && description.trim() !== '') ||
			(qty && qty.trim() !== '' && qty !== '0') ||
			(unitPrice && unitPrice.trim() !== '' && unitPrice !== '0.0') ||
			(servicePrice && servicePrice.trim() !== '' && servicePrice !== '0.0')) {
			hasData = true;
			return false; // Break out of each loop
		}
	});

	// Show or hide the expand all header based on data presence
	if (hasData) {
		$('#expandAllHeader').show();
	} else {
		$('#expandAllHeader').hide();
	}
}

// Function to show expand all header (called when data is loaded)
function showExpandAllHeader() {
	$('#expandAllHeader').show();
}

// Function to hide expand all header (called when table is empty)
function hideExpandAllHeader() {
	$('#expandAllHeader').hide();
}

// ==================== MULTI-CELL SELECT & BULK PASTE ====================
// Select a block of cells (drag or Shift+click), copy one value, Ctrl+V to
// fill all selected cells. Paste a tab/newline grid (from Excel) to fill row/col-wise.
var salesTableSelection = {
	active: false,
	anchor: null,
	focus: null,
	drag: false
};

// Is this td a fillable target? Editable text input, not disabled/readonly/hidden.
function salesCellIsEditable(td){
	var $input = $(td).find('input[type="text"]').filter(':not(:disabled):not([readonly])').first();
	return $input.length > 0;
}

// Row/col position of a td (relative to #salesTable tbody)
function salesGetCellPos(td){
	return { row: $(td).closest('tr').index(), col: $(td).index() };
}

function salesCellInRange(row, col){
	if(!salesTableSelection.anchor || !salesTableSelection.focus) return false;
	var r1 = Math.min(salesTableSelection.anchor.row, salesTableSelection.focus.row);
	var r2 = Math.max(salesTableSelection.anchor.row, salesTableSelection.focus.row);
	var c1 = Math.min(salesTableSelection.anchor.col, salesTableSelection.focus.col);
	var c2 = Math.max(salesTableSelection.anchor.col, salesTableSelection.focus.col);
	return row >= r1 && row <= r2 && col >= c1 && col <= c2;
}

function salesUpdateSelectionHighlight(){
	$('#salesTable tbody td.sales-cell-selected').removeClass('sales-cell-selected');
	if(!salesTableSelection.active || !salesTableSelection.anchor || !salesTableSelection.focus) return;
	$('#salesTable tbody tr').each(function(row){
		$(this).children('td').each(function(col){
			if(salesCellInRange(row, col) && salesCellIsEditable(this)){
				$(this).addClass('sales-cell-selected');
			}
		});
	});
}

function salesClearSelection(){
	salesTableSelection.active = false;
	salesTableSelection.anchor = null;
	salesTableSelection.focus = null;
	salesTableSelection.drag = false;
	$('#salesTable tbody td.sales-cell-selected').removeClass('sales-cell-selected');
}

// Ordered list of fillable cells within the active selection
function salesGetFillableCells(){
	var cells = [];
	if(!salesTableSelection.anchor || !salesTableSelection.focus) return cells;
	var r1 = Math.min(salesTableSelection.anchor.row, salesTableSelection.focus.row);
	var r2 = Math.max(salesTableSelection.anchor.row, salesTableSelection.focus.row);
	var c1 = Math.min(salesTableSelection.anchor.col, salesTableSelection.focus.col);
	var c2 = Math.max(salesTableSelection.anchor.col, salesTableSelection.focus.col);
	$('#salesTable tbody tr').each(function(row){
		if(row < r1 || row > r2) return;
		var $tr = $(this);
		$tr.children('td').each(function(col){
			if(col < c1 || col > c2) return;
			var $input = $(this).find('input[type="text"]').filter(':not(:disabled):not([readonly])').first();
			if($input.length > 0){
				cells.push({ td: this, row: row, col: col, input: $input });
			}
		});
	});
	return cells;
}

// Numeric columns return true
function salesIsNumericCell($input){
	return $input.hasClass('qty') || $input.hasClass('unitPrice') || $input.hasClass('servicePrice')
		|| $input.hasClass('slNo') || $input.hasClass('num');
}

function salesIsNumericValue(value){
	if(value == null || value == '') return false;
	return /^-?\d*\.?\d+$/.test(value.replace(/,/g, ''));
}

function salesTriggerRecalc(){
	$('#salesTable tbody input.qty:not(:disabled):not([readonly]), #salesTable tbody input.unitPrice:not(:disabled):not([readonly]), #salesTable tbody input.servicePrice:not(:disabled):not([readonly])').trigger('change');
}

$(document).on('mousedown', '#salesTable tbody input[type="text"]:not(:disabled):not([readonly])', function(e){
	if(e.button !== 0) return;
	var t = salesGetCellPos(this.parentElement);
	if(!e.shiftKey){
		salesTableSelection.anchor = t;
	}
	salesTableSelection.focus = t;
	salesTableSelection.active = true;
	salesTableSelection.drag = true;
	salesUpdateSelectionHighlight();
});

$(document).on('mousemove', function(e){
	if(!salesTableSelection.drag) return;
	var el = document.elementFromPoint(e.clientX, e.clientY);
	var $td = $(el).closest('td');
	if($td.length && $td.closest('#salesTable tbody').length){
		var t = salesGetCellPos($td[0]);
		if(!salesTableSelection.focus || t.row !== salesTableSelection.focus.row || t.col !== salesTableSelection.focus.col){
			salesTableSelection.focus = t;
			salesUpdateSelectionHighlight();
		}
	}
});

$(document).on('mouseup', function(e){
	if(!salesTableSelection.drag) return;
	salesTableSelection.drag = false;
	if(salesTableSelection.active){
		var $td = $(e.target).closest('td');
		var t = $td.length ? salesGetCellPos($td[0]) : null;
		var inRange = t && salesCellInRange(t.row, t.col);
		if(!inRange){
			var anchor = salesTableSelection.anchor;
			var $anchorInput = $('#salesTable tbody tr').eq(anchor.row).children('td').eq(anchor.col).find('input[type="text"]:not(:disabled):not([readonly])').first();
			if($anchorInput.length){
				setTimeout(function(){ $anchorInput.focus(); }, 0);
			}
		}
	}
});

$(document).on('mousedown', function(e){
	if(!$(e.target).closest('#salesTable').length){
		salesClearSelection();
	}
});

$(document).on('keydown', function(e){
	if(e.key === 'Escape'){
		salesClearSelection();
	}
});

// Single text value (no tabs/newlines) -> true
function salesIsSingleValue(text){
	return !/[\r\n\t]/.test(text);
}

$(document).on('paste', '#salesTable', function(e){
	if(!salesTableSelection.active || !salesTableSelection.anchor || !salesTableSelection.focus) return;

	var $target = $(e.target).closest('td');
	if(!$target.length) return;
	var t = salesGetCellPos($target[0]);
	if(!salesCellInRange(t.row, t.col)) return;

	var clipboardText = (e.originalEvent.clipboardData && e.originalEvent.clipboardData.getData('text')) || '';
	if(clipboardText === '') return;

	var cells = salesGetFillableCells();
	var singleValue = salesIsSingleValue(clipboardText);
	if(cells.length <= 1 && singleValue) return; // normal single-cell paste

	e.preventDefault();

	var values;
	if(singleValue){
		values = [clipboardText];
	}else{
		// split into grid rows/cols
		values = clipboardText.split(/\r?\n/).map(function(row){
			return row.split('\t');
		});
	}

	// Validate all assignments before applying (all-or-nothing)
	var assignments = [];
	for(var i = 0; i < cells.length; i++){
		var cell = cells[i];
		var value;
		if(singleValue){
			value = values[0];
		}else{
			var rOff = cell.row - Math.min(salesTableSelection.anchor.row, salesTableSelection.focus.row);
			var cOff = cell.col - Math.min(salesTableSelection.anchor.col, salesTableSelection.focus.col);
			value = values[rOff] ? values[rOff][cOff] : null;
			if(value == null || value === '') continue; // leave blank cells untouched
		}
		if(value != null){
			if(salesIsNumericCell(cell.input) && !salesIsNumericValue(value)){
				$.error('Pasted value "' + value.trim() + '" is not a valid number.');
				salesClearSelection();
				return;
			}
			assignments.push({ input: cell.input, value: value });
		}
	}

	for(var j = 0; j < assignments.length; j++){
		var asg = assignments[j];
		var val = asg.value;
		if(salesIsNumericCell(asg.input)){
			val = val.replace(/,/g, '');
		}
		asg.input.val(val);
	}

	if(assignments.length > 0){
		salesTriggerRecalc();
	}
	salesClearSelection();
});

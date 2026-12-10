<%@ page language="java" contentType="text/html; charset=ISO-8859-1"
	pageEncoding="ISO-8859-1"%>

<%@ taglib prefix="spring" uri="http://www.springframework.org/tags"%>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core"%>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form"%>
<%@ taglib uri="http://tiles.apache.org/tags-tiles" prefix="tiles"%>
<%@ taglib prefix="security" uri="http://www.springframework.org/security/tags"%>
<security:authorize access="hasAuthority('SALES_ORDER_DELETE')" var="canDeleteSalesOrder" />


<c:url var="ROOT" value="/"></c:url>
<c:url var="RESOURCES" value="/resources/"></c:url>
<%
response.setHeader("Cache-Control", "no-cache, no-store, must-revalidate"); // HTTP 1.1.
response.setHeader("Pragma", "no-cache"); // HTTP 1.0.
%>
<!DOCTYPE html>
<html>

<head>
	<meta charset="ISO-8859-1">
	<title>
		<tiles:insertAttribute name="title" />
	</title>
	<tiles:insertAttribute name="header-resources" />



	<link rel="stylesheet" href="${pageContext.request.contextPath}/resources/css/salesOrder.css">
	<script src="<c:url value="/resources/js/salesOrder.js" />"></script>
	<script src="<c:url value="/resources/js/draftChooser.js" />"></script>
	<script src="<c:url value="/resources/js/salesOrderDraft.js" />"></script>
	<script src="${RESOURCES}js/common.js" ></script>

	<c:if test="${!canDeleteSalesOrder}">
	<style type="text/css">
	.deleteButton{ display: none !important; }
	.deleteDesignBtn{ display: none !important; }
	</style>
	</c:if>

	<!--  <link rel="stylesheet" href="//code.jquery.com/ui/1.12.1/themes/base/jquery-ui.css">
 <script src="https://code.jquery.com/ui/1.12.1/jquery-ui.js"></script> -->
<script type="text/javascript">
var customerPartyList =${customerPartyList};
var itemList=${itemList};
var unitsList=${unitsList};
var salesOrderList=${salesOrderList};
var obj = '${salesOrderObj}';
obj = obj.replace(/\&/g, "\'");
obj = obj.replace(/\&/g, "\"");

 var salesOrderObj = "";
 if ('${salesOrderObj}' != null && '${salesOrderObj}' != "") {
	 salesOrderObj= $.parseJSON(obj);
 }
 var userName=${userName};
 var role=${role};
 var lockAllButtons = true;
 
/* if ('${salesOrderObj}' != null && '${salesOrderObj}' != "") {
	
	salesOrderObj= $.parseJSON('${salesOrderObj}');
}  */
</script>
<style type="text/css">
.lbl-biiling-popup{
	font-weight: 700;
}
/* .ui-autocomplete {
    max-height: 500px;
    overflow-y: auto;
    overflow-x: hidden;
    padding-right: 20px;
}

* html .ui-autocomplete {
    height: 100px;
} */

.CellWithComment{
  position:relative;
}

.CellComment{
  display:none;
  /* position:absolute;  */
  z-index:100;
  border:1px;
  background-color:white;
  border-style:solid;
  border-width:1px;
  border-color:black;
  padding:3px;
  color:black; 
  top:20px; 
  left:20px;
}

.modal-header {
  cursor: move;
  background: #007bff;
  color: #fff;
  padding: 10px;
  font-weight: bold;
}
.modal-body {
  padding: 10px;
}
.wrapper {
  zoom: 80%;
}
</style></head>

<body>
	<body class="hold-transition sidebar-mini layout-fixed">
		<div class="wrapper">
			<tiles:insertAttribute name="header" />
			<tiles:insertAttribute name="sideMenu" />

			<div class="content-wrapper bg-white">
				<%-- <tiles:insertAttribute name="pageHeader" /> --%>
				<div id="salesDiv" class="card">
					<div class="card-body table-responsive p-0">
						<form:form id="salesOrderForm1" method="POST" modelAttribute="salesOrder" enctype="multipart/form-data"
							action="${pageContext.request.contextPath}/add/salesOrder">
							<input type="hidden" name="id" id="soId" />
							<input type="hidden" name="draftId" id="draftId" />
							<input type="hidden" name="openedState" id="openedState" value="<c:out value='${openedState}'/>" />
							<input type="hidden" name="party" id="party" />
							<input type="hidden" name="item" id="item" />
							<input type="hidden" name="shippingAddress" id="shippingAddress" />
							<input type="hidden" name="billingAddress" id="billingAddress" />
							<input type="hidden" name="otherTermsAndConditions" id="otherTermsAndConditions" />
							<input type="hidden" name="paymentTerms" id="paymentTerms" />
							<input type="hidden" name="modeOfPayment" id="modeOfPayment" />
							<input type="hidden" name="jurisdiction" id="jurisdiction" />
							<input type="hidden" name="freight" id="freight" />
							<input type="hidden" name="delivery" id="delivery" />
							<input type="hidden" name="warranty" id="warranty" />
							<input type="hidden" name="clientPoNumber" id="clientPo" />
							<input type="hidden" name="clientPoDate" id="poDate" />
							<input type="hidden" name="projectClosureDate" id="closureDate"/>
							<input type="hidden" name="region" id="region" />
							<input type="hidden" name="responsiblePerson" id="responsiblePerson" />
							<input type="hidden" name="shippingAddress1" id="shippingAddressPartyId" />
							<div class="sales-items-scroll" role="region" aria-label="Sales order items" tabindex="0">
							<input type="hidden" id="amendmentMode" value="${amendmentMode == true ? 'true' : 'false'}"/>
							<table id="salesTable" class="table table-head-fixed table-hover">
								<thead id="table-header font">
									<tr>
										<th width="5%" rowspan="2" class="thStyle">Sl.No</th>
										<!-- 	<th width="10%">Items</th> -->
										<th width="35%" rowspan="2" class="thStyle" >Description</th>
										<th width="5%" rowspan="2" class="thStyle">Model No</th>
										<th width="5%" rowspan="2" class="thStyle">HSN</th>
										<th width="5%" rowspan="2" class="thStyle">SAC</th>
										<th width="8%" rowspan="2" class="thStyle">Qty</th>
										<th width="6%" rowspan="2" class="thStyle amd-col">AMDQTY</th>
										<th width="7%" rowspan="2" class="thStyle">Unit</th>
										<th colspan="2" class="sales-price-header" style="text-align: center;">Price</th>
										<th width="11%" rowspan="2" class="thStyle">Amount</th>
										<th align="center" rowspan="2" class="sales-actions-header"><i class="add fa fa-plus-square fa-2x"
												aria-hidden="true"></i></th>
										<th rowspan="2" id="designColumnHeader" style="display:none; width:76px;" aria-label="Design">Design</th>
										<th align="center" rowspan="2" class="thStyle expandAllHeader" id="expandAllHeader" title="Expand All" width="3%" style="display:none;">
										<input type="checkbox" id="masterToggleBrief" title="Check to expand all descriptions" style="cursor:pointer;">
										</th>
									</tr>

									<!--dividing a cloumn into two rows-->
									<tr>
										<th class="sales-price-column">Supply</th>
										<th class="sales-price-column">Service</th>
									</tr>
								</thead>
								<tbody id="table-body">
									<tr>
										<td width="5%"><form:input type="text" id="slNo0" name="items[0].slNo"
												path="items[0].slNo" class="form-control PositionofTextbox slNo"
												value="" /></td>
										<!-- <td width="10%">  <select id="itemDropDown0" class="form-control" style="width:125px;height: 25px; padding: 1.5px; border-radius: 0;" >
                 <option>Select Model:</option>
                  </select>
                  </td> -->
										<td width="35%" class="CellWithComment">
											<form:input type="text" id="description0" path="items[0].description"
												name="items[0].description" 
												class="form-control PositionofTextbox description"  value="" />
											<form:errors path="items[0].description" cssClass="error" /><span
												id="descriptionDiv0" ></span>
										</td>

										<td width="5%">
											<form:input type="text" id="modelNo0" name="items[0].modelNo"
												path="items[0].modelNo" class="form-control PositionofTextbox"
												value="" />
											<form:errors path="items[0].modelNo" cssClass="error" />
										</td>
										<td width="5%">
											<form:input type="text" id="hsnCode0" name="items[0].hsnCode"
												path="items[0].hsnCode" class="form-control PositionofTextbox num" />
											<form:errors path="items[0].hsnCode" cssClass="error" />
										</td>
										<td width="5%">
											<form:input type="text" id="servicehsnCode0" name="items[0].servicehsnCode"
												path="items[0].servicehsnCode"
												class="form-control PositionofTextbox num" />
											<form:errors path="items[0].servicehsnCode" cssClass="error" />
										</td>
										<td width="8%">
											<form:input type="text" id="qty0" name="items[0].quantity"
												path="items[0].quantity" class="form-control PositionofTextbox qty"
												value="" />
											<form:errors path="items[0].quantity" cssClass="error" /><span
												id="qtyDiv0"></span></td>
										<td width="6%" class="amd-col"><input type="text" id="amdQty0" name="items[0].amendedQuantity" class="form-control PositionofTextbox amdQty alignright" value="0" /></td>

										<td width="7%">
											<form:select class="form-control select2 PositionofTextbox unit" 
				                                id="unit0" name="items[0].unit" path="items[0].unit" style="padding: 0;">
				                               <option value="">Select Unit:</option>
								               </form:select> 
											<span id="unitDiv0"></span>
										</td>
										
										<td width="9%">
											<form:input type="text" step="0.01" id="unitPrice0"
												name="items[0].unitPrice" path="items[0].unitPrice"
												class="form-control PositionofTextbox unitPrice alignright" value="" />
											<form:errors path="items[0].unitPrice" cssClass="error" /><span
												id="unitPriceDiv0"></span>
										</td>

										<td width="9%">
											<form:input type="text" step="0.01" id="servicePrice0"
												name="items[0].servicePrice" path="items[0].servicePrice"
												class="form-control PositionofTextbox servicePrice alignright"
												value="" />
											<form:errors path="items[0].servicePrice" cssClass="error" /><span
												id="servicePriceDiv0"></span>
										</td>

										<td width="11%">
											<form:input type="text" id="amount0" name="items[0].amount"
												path="items[0].amount"
												class="form-control PositionofTextbox amount alignright" value="" />
											<form:errors path="items[0].amount" cssClass="error" /><span
												id="amountDiv0"></span></td>
										<td align="center"><i class="deleteButton fa fa-trash" aria-hidden="true"></i>
										</td>
										<td style="display:none" id="designTd0" align="center"><a href="#" aria-hidden="true" class="design" id="design0">Design</a>
										</td>
										<td class="hideTd"><input type="hidden" id="salesItemId0" name="items[0].id"/></td>
										<td style="display:none" id="toggleBriefTd0" class="toggleBriefTd"><input type="checkbox" id="toggleBrief0" class="toggleBrief"></td>
									</tr>
									<!-- <tr></tr> -->
								</tbody>
								<tfoot id="table-footer">
									<tr>
										<td colspan="6" aria-hidden="true"></td>
										<td class="task-label" style="text-align: right; white-space: nowrap;">Total</td>
										<td>
											<form:input type="text" id="total" name="total" path="total"
												class="form-control PositionofTextbox total alignright" value="" />
										</td>
									</tr>
									<tr id="taxDropDownRow">
										<td colspan="6" aria-hidden="true"></td>
										<td class="task-label" style="text-align: right; white-space: nowrap;">Tax Rate</td>
										<td><select id="taxDropDown" name="gstRate"
												class="form-control" style="width: 100%; min-width: 130px; height: 32px; font-size: 14px; border-radius: 0;">
												<option value="18">GST@18%</option>
												<option value="12">GST@12%</option>
												<option value="0">GST@0%</option>
											</select></td>
									</tr>
									<tr id="gstRow">
										<td colspan="6" aria-hidden="true"></td>
										<td class="task-label" id="gstrate" style="text-align: right; white-space: nowrap;">GST@</td>
										<td>
											<form:input type="text" id="gst" name="gst" path="gst"
												class="form-control PositionofTextbox gst alignright" value="" />
										</td>
									</tr>
									<tr>
										<td colspan="6" aria-hidden="true"></td>
										<td class="task-label" style="text-align: right; white-space: nowrap;">Grand Total</td>
										<td>
											<form:input type="text" id="grandTotal" name="grandTotal" path="grandTotal"
												class="form-control PositionofTextbox grandTotal alignright" value="" />
										</td>
									</tr>
								</tfoot>
							</table>
							</div>
							<div class="button-div-style" align="center" id="buttonDiv">
								<button type="button" id="saveSalesOrder" class="btn btn-primary btn-sm btn-inline">
									Save
								</button>

								<button type="button" id="saveDraft" class="btn btn-secondary btn-sm btn-inline" style="display:none">Save as Draft</button>
								<span id="draftStatus" class="text-muted small ml-2" role="status"></span>

								<button type="button" id="resetSalesOrder"
									class="btn btn-primary btn-sm btn-inline">Cancel
								</button>

							</div>

						</form:form>
					</div>

				</div>

			</div>

			<tiles:insertAttribute name="footer" />
		</div>
	<!-- ./wrapper -->
	<div id="soAddressSlectionPopup" class="modal show" tabindex="-1" role="dialog" aria-hidden="true">
    <div class="modal-dialog modal-lg">
        <div class="modal-content" style="width: 100%;">
            <div class="modal-header custom-box-header-modal">
                <h5 style="height: 18px;"><span>Billing and Shipping Details : </span></h5><button type="button" class="close buttonDismiss" data-dismiss="modal" style="outline: none;">&times;</button>
            </div>
            <div class="modal-body"><div id="soStep1">
            <div class="row" style="padding: 10px;">
            <label for="projectClosureDate" class="lbl-biiling-popup">Project Closure Date : &nbsp;</label>
            <div class="col-md-4 form-inline">
            <!-- <span style="padding-bottom: 5px;"> Project Closure Date : </span> -->
               <input type="text" name="projectClosureDate" id="projectClosureDate" readonly="readonly" class="form-control PositionofTextbox"/>
            </div>
            
              <span style="padding-bottom: 5px;" id="region" class="lbl-biiling-popup"> Region: &nbsp;</span>
                 <select id="regionDropdown" class="form-control select2 select2-hidden-accessible dropdownWidth230">
					    <option selected value="">Select Region</option>
                  </select>
                  <span style="padding-bottom: 5px;padding-top:5px" id="respPerson" class="lbl-biiling-popup"> Responsible Person: &nbsp;</span>
                 <select id="respPersonDropdown" class="form-control select2 select2-hidden-accessible dropdownWidth230">
					    <option selected value="">Select Responsible Person</option>
                  </select>
            </div>
              <div class="row">
               <!-- billing address div -->
               <div class="col-lg-6">
                <div class="card" style="padding: 10px; height: 180px;">
                  <span style="padding-bottom: 5px;" class="lbl-biiling-popup"> Billing Address : </span>
                  <select style="width: 100%; padding: 0px;" id="billingClientsDropdown" class="form-control form-control-sm select2">
                  	<option value="" selected>Select Clients</option>
                  	</select>
                 <span style="height: 10px;" class="lbl-biiling-popup"> </span>
                  <select style="width: 100%; padding: 0px;" id="billingAddressDropdown" class="form-control form-control-sm select2">
                  <!-- <option value="" selected>Select Billing Address</option> -->
                  	</select>
                  <div class="" style="margin-top: 5px; font-size: 14px;" id="billingAddressContent">
			             
			      </div>
                </div><!-- /.billing address closed -->
               </div>
              
              <!-- Client Name dropdown Div -->
              <div class="col-lg-6">
              <div class="card" style="padding: 10px; height: 180px;">
                  <span style="padding-bottom: 5px;" class="lbl-biiling-popup"> Shipping Address : </span> 
                  <select style="width: 100%; padding: 0px;" id="clientsDropdown" class="form-control form-control-sm select2">
                  	<option value="" selected>Select Clients</option>
                  	</select>
			            <!-- /.contents div -->
                
              <!-- /.Client Name dropdown Div closed -->
                <!-- shipping address div -->
                
                 <span style="height: 10px;" class="lbl-biiling-popup"> </span>
                 <select style="width: 100%; padding: 0px;" id="shippingAddressDropdown" class="form-control form-control-sm select2">
                  		<option value="" selected>Select Shipping Address</option>
                  	</select>
                  	 <div class="" style="margin-top: 5px; font-size: 14px;" id="shippingAddressContent">
			             
			            </div>
                
                </div> <!-- /.shipping address closed -->
                </div>
                
                
              </div><!-- /.addresses row closed --> 
               <!-- row for terms and conditions -->
              <div class="row" style="padding-top: 40px;">
                 <!-- mode of payment div -->
                <div class="col-md-3" id="modeOfPayment">
                <span class="lbl-biiling-popup">  Mode of payment : </span>
                  <select style="width: 100%; padding: 0px;" id="modeOfPaymentDropdown" class="form-control form-control-sm select2">
                  	
                  </select>
                </div>  <!-- /.mode of payment div closed-->
                
                 <!-- jurisdiction div -->
                <div class="col-md-2" id="jurisdiction">
                  <span class="lbl-biiling-popup">Jurisdiction : </span>
                  <select style="width: 100%; padding: 0px;" id="jurisdictionDropdown" class="form-control form-control-sm select2">
                  	
                  	
                  </select>
                </div>  <!-- /.jurisdiction div closed-->
                
                 <!-- freight div -->
                <div class="col-md-2" id="freight">
                 <span class="lbl-biiling-popup"> Freight : </span> 
                  <select style="width: 100%; padding: 0px;" id="freightDropdown" class="form-control form-control-sm select2">
                 
                  </select>
                </div>  <!-- /.freight div closed-->
                
                 <!-- Delivery -->
                <div class="col-md-2" id="delivery">
                  <span class="lbl-biiling-popup">Delivery : </span> 
                  <select style="width: 100%; padding: 0px;" id="deliveryDropdown" class="form-control form-control-sm select2">
                  	
                  </select>
                </div>  <!-- /.Delivery closed-->
                
                 <!-- Warranty -->
                <div class="col-md-3" id="warranty">
                 <span class="lbl-biiling-popup"> Warranty : </span> 
                  <select style="width: 100%; padding: 0px;" id="warrantyDropdown" class="form-control form-control-sm select2">
                  	
                  </select>
                </div>  <!-- /.Warranty closed-->
                
                
                </div><!-- /.terms and conditions closed -->
				</div><!-- /#soStep1 -->
				<!-- step 2: payment terms -->
				<div id="soStep2" style="display:none;">
					<style>
						#soAddressSlectionPopup .modal-header h5{display:inline-block;margin:0;}
						#soAddressSlectionPopup .modal-body{max-height:calc(100vh - 170px);overflow-y:auto;}
						#soAddressSlectionPopup .modal-dialog.soPayStep{width:620px;max-width:calc(100% - 20px);}
						#soStep2 table.ptTable{width:100%;border-collapse:collapse;table-layout:fixed;margin:0 0 10px;}
						#soStep2 .ptTable th,#soStep2 .ptTable td{border:1px solid #dee2e6;padding:3px 8px;vertical-align:middle;}
						#soStep2 .ptTable thead th,#soStep2 .ptTable tfoot td{background:#f4f6f9;font-weight:600;}
						#soStep2 .ptNo{text-align:center;}
						#soStep2 .ptCell{display:flex;align-items:center;}
						#soStep2 .ptCell input{flex:1;min-width:0;height:28px;padding:2px 8px;text-align:right;}
						#soStep2 .ptCell span{width:22px;padding-left:6px;color:#6c757d;}
						#soStep2 .ptMeta{display:flex;flex-wrap:wrap;align-items:center;gap:8px 24px;}
						#soStep2 .ptMeta label{margin:0;font-weight:600;}
						#soStep2 .ptMeta select{height:28px;width:150px;padding:2px 8px;display:inline-block;}
						#soStep2 .ptPdc{display:flex;align-items:center;cursor:pointer;}
						#soStep2 .ptPdc input{margin:0 6px 0 0;}
					</style>
					<div style="font-size:14px;font-weight:600;">Payment Terms <span style="font-size:12px;font-weight:400;color:#6c757d;">(total must be 100%)</span></div>
					<table class="ptTable" style="margin-top:6px;">
						<colgroup><col style="width:36px"><col><col style="width:130px"></colgroup>
						<thead><tr><th class="ptNo">#</th><th>Stage</th><th style="text-align:right;">Percentage</th></tr></thead>
							<tbody>
<tr><td class="ptNo">1</td><td>Advance</td><td><div class="ptCell"><input type="number" min="0" max="100" step="0.01" id="ptAdvance" class="form-control ptInput"><span>%</span></div></td></tr>
<tr><td class="ptNo">2</td><td>TDS / Drawing</td><td><div class="ptCell"><input type="number" min="0" max="100" step="0.01" id="ptTds" class="form-control ptInput"><span>%</span></div></td></tr>
<tr><td class="ptNo">3</td><td>Against Supply</td><td><div class="ptCell"><input type="number" min="0" max="100" step="0.01" id="ptSupply" class="form-control ptInput"><span>%</span></div></td></tr>
<tr><td class="ptNo">4</td><td>Against Installation</td><td><div class="ptCell"><input type="number" min="0" max="100" step="0.01" id="ptInstall" class="form-control ptInput"><span>%</span></div></td></tr>
<tr><td class="ptNo">5</td><td>Against Testing and Commissioning</td><td><div class="ptCell"><input type="number" min="0" max="100" step="0.01" id="ptTesting" class="form-control ptInput"><span>%</span></div></td></tr>
<tr><td class="ptNo">6</td><td>Handover</td><td><div class="ptCell"><input type="number" min="0" max="100" step="0.01" id="ptHandover" class="form-control ptInput"><span>%</span></div></td></tr>
<tr><td class="ptNo">7</td><td>Retention</td><td><div class="ptCell"><input type="number" min="0" max="100" step="0.01" id="ptRetention" class="form-control ptInput"><span>%</span></div></td></tr>
							</tbody>
						<tfoot><tr><td></td><td>Total <span id="ptTotalMsg" style="font-size:12px;font-weight:400;margin-left:6px;"></span></td><td style="text-align:right;padding-right:30px;"><span id="ptTotal">0</span> %</td></tr></tfoot>
					</table>
					<div class="ptMeta">
						<label for="ptPeriod">Payment period</label>
						<select id="ptPeriod" class="form-control">
							<option value="">Select days</option>
							<option value="15">15 days</option><option value="30">30 days</option><option value="45">45 days</option>
							<option value="60">60 days</option><option value="90">90 days</option><option value="100">100 days</option>
						</select>
						<label class="ptPdc"><input type="checkbox" id="ptPdc">PDC</label>
					</div>
				</div>
					</div><!-- /.modal-body closed -->

						<div class="modal-footer">
							<button type="button" class="btn btn-default btn-sm" id="soBackBtn" style="display:none;">Back</button>
							<button type="button" class="btn btn-primary btn-sm" id="soNextBtn">Next</button>
							<button type="button" class="btn btn-primary btn-sm" id="saveSoBtn" style="display:none;">Submit</button>
							<button class="btn btn-default btn-sm buttonDismiss" data-dismiss="modal">Close</button>
						</div>

				</div>
			</div>
		</div>
		
		<!--Design model starts -->
		<div class="modal fade" tabindex="-1" role="dialog"
				id="designModal" >
				<div class="modal-dialog" role="document">
					<div class="modal-content" style="width:600px">
						<div class="modal-header custom-box-header-modal">
						<h5  class="modal-title" id="designHeader"></h5>
							<button type="button" class="close buttonDismiss" data-dismiss="modal"
								aria-label="Close" style="outline: none;">
								<span aria-hidden="true" >&times;</span>
								
							</button>
							
						</div>
						<form class="form" id="designForm">	
						<div class="modal-body no-padding">
						
						<input type="hidden" id="salesItemId" name="salesItemId"/>
						 <table class="modalTableBar botHeader"
									id="designTable">
									<thead>
										<tr>
											<th style="width: 50%">Model No</th>
											<th style="width: 27%">Unit</th>
											<th style="width: 17%">Quantity</th>
											<th style="width: 6%" class="addDesignCol"><i class="fa fa-plus-square addrow"
												aria-hidden="true"></i></th>
										</tr>
									</thead>
									<tbody>
										<tr>
										<td><select style="width: 100%; padding: 0px;" id="itemModel0" name="items[0].itemId" class="form-control form-control-sm select2 itemModel">
										<option value="" selected>Select Model No:</option></select></td>
										<td><input type="text" id="unitMod0" class="form-control PositionofTextbox unit" /></td>
										<td><input type="text" id="quantity0" name="items[0].quantity" class="form-control PositionofTextbox" /></td>
										<td class="addDesignCol"></td>
										</tr>
									</tbody>
								</table>
						</div>
							<div class="button-div-style" align="center">
						
								<button id="saveDesign" 
									class="btn btn-primary btn-sm btn-inline">Save</button>

								<button type="button" class="btn btn-primary btn-sm buttonDismiss" data-dismiss="modal">Close</button>

							</div>
						</form>
						<div style="margin: 20px 20px 20px 20px;">
							
							<table id="designList"
								class='table table-bordered table-striped dataTable'
								style="width: 100%">

							</table>


								</div>
									
					</div>
					<!-- /.modal-content -->
				</div>
				
			</div>

	</body>

</html>

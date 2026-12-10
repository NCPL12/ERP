package com.ncpl.sales.repository;

import java.sql.Timestamp;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.ncpl.sales.model.ItemMaster;

@Repository
public interface ItemMasterRepo extends JpaRepository<ItemMaster,String>{
    @Query("SELECT new map(im.id as id, im.model as model, im.itemName as itemName, im.hsnCode as hsnCode, im.gst as gst, u.name as unitName, u.id as unitId) FROM ItemMaster im LEFT JOIN im.item_units u ORDER BY lower(im.model), im.id")
    List<java.util.Map<String,Object>> findPoLookupItems();


	@Query(" from ItemMaster where model=?1 ")
	public ItemMaster getItemByModelNo(String model);

	// Lightweight id+model projection for lookup dropdowns that don't need every column
	@Query("SELECT new map(im.id as id, im.model as model) FROM ItemMaster im")
	public List<java.util.Map<String, Object>> findAllIdAndModel();

	@Query(" from ItemMaster where lower(trim(model)) = lower(trim(:model)) ")
	public ItemMaster getItemByModelNoNormalized(@Param("model") String model);

	@Query(" from ItemMaster where lower(model) like concat('%', lower(:model), '%') ")
	public List<ItemMaster> findByModelContainingIgnoreCase(@Param("model") String model);
	@Query(value="SELECT * from tbl_item_master WHERE created>=:fromDate and created<=:toDate",nativeQuery = true)
	List<ItemMaster> findItemListByDateUpdated(Timestamp fromDate, Timestamp toDate);
	@Query(value = "SELECT * FROM  tbl_item_master WHERE id IN (SELECT item_master_id from tbl_stock where quantity>0)",nativeQuery = true)
	public List<ItemMaster> findAllItemsWhereStockQtyNonZero();
	@Query(" from ItemMaster where tool_tracker=false and company_assets=false ")
	public List<ItemMaster> findItemListWithoutTools();
	@Query(" from ItemMaster where tool_tracker=true ")
	public List<ItemMaster> findItemListWithTools();
	@Query(" from ItemMaster where model=?1 ")
	public boolean existsByModelNumber(String model);
	@Query(" from ItemMaster where company_assets=true ")
	public List<ItemMaster> findItemListWithComapnyAssets();
	
	// Item Master listing: tools and company assets are left out
		Page<ItemMaster> findByToolTrackerFalseAndCompanyAssetsFalse(Pageable pageable);

		long countByToolTrackerFalseAndCompanyAssetsFalse();

	// Optimized search methods for pagination
		@Query("SELECT im FROM ItemMaster im WHERE im.toolTracker = false AND im.companyAssets = false AND ("
				+ "lower(im.model) LIKE lower(concat('%', ?1, '%')) OR lower(im.itemName) LIKE lower(concat('%', ?2, '%')) "
				+ "OR lower(im.hsnCode) LIKE lower(concat('%', ?3, '%')))")
		Page<ItemMaster> findByModelContainingIgnoreCaseOrItemNameContainingIgnoreCaseOrHsnCodeContainingIgnoreCase(
			String model, String itemName, String hsnCode, Pageable pageable);

		@Query("SELECT count(im) FROM ItemMaster im WHERE im.toolTracker = false AND im.companyAssets = false AND ("
				+ "lower(im.model) LIKE lower(concat('%', ?1, '%')) OR lower(im.itemName) LIKE lower(concat('%', ?2, '%')) "
				+ "OR lower(im.hsnCode) LIKE lower(concat('%', ?3, '%')))")
		long countByModelContainingIgnoreCaseOrItemNameContainingIgnoreCaseOrHsnCodeContainingIgnoreCase(
			String model, String itemName, String hsnCode);
		
		// Pagination methods for toolTracker items
		@Query(value = "SELECT * FROM tbl_item_master WHERE tool_tracker=1 AND (model LIKE CONCAT('%', :search, '%') OR item_name LIKE CONCAT('%', :search, '%') OR hsn_code LIKE CONCAT('%', :search, '%'))", nativeQuery = true)
		Page<ItemMaster> findToolTrackerItemsWithSearch(@Param("search") String search, Pageable pageable);
		
		@Query(value = "SELECT * FROM tbl_item_master WHERE tool_tracker=1", nativeQuery = true)
		Page<ItemMaster> findToolTrackerItems(Pageable pageable);
		
		@Query(value = "SELECT COUNT(*) FROM tbl_item_master WHERE tool_tracker=1 AND (model LIKE CONCAT('%', :search, '%') OR item_name LIKE CONCAT('%', :search, '%') OR hsn_code LIKE CONCAT('%', :search, '%'))", nativeQuery = true)
		long countToolTrackerItemsWithSearch(@Param("search") String search);
		
		@Query(value = "SELECT COUNT(*) FROM tbl_item_master WHERE tool_tracker=1", nativeQuery = true)
		long countToolTrackerItems();
		
		@Query("SELECT im FROM ItemMaster im WHERE im.id IN :itemIds")
		List<ItemMaster> findByIdIn(@Param("itemIds") List<String> itemIds);

		@Query("SELECT im FROM ItemMaster im WHERE im.model IN :models")
		List<ItemMaster> findByModelIn(@Param("models") java.util.Collection<String> models);

		@Query(value = "SELECT im.model, u.name AS unit_name FROM tbl_item_master im LEFT JOIN tbl_units u ON u.id = im.units_id ORDER BY im.model", nativeQuery = true)
		List<Object[]> findModelAndUnitList();

		@Query(value = "SELECT id, model FROM tbl_item_master ORDER BY model", nativeQuery = true)
		List<Object[]> findGrnItemList();


}
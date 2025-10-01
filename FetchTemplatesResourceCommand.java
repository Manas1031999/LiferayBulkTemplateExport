package com.liferay.bulk.template.exporter.action;

import com.liferay.bulk.template.exporter.constants.LiferayBulkTemplateExportPortletKeys;
import com.liferay.dynamic.data.mapping.model.DDMTemplate;
import com.liferay.dynamic.data.mapping.service.DDMTemplateLocalService;
import com.liferay.portal.kernel.json.JSONArray;
import com.liferay.portal.kernel.json.JSONFactoryUtil;
import com.liferay.portal.kernel.json.JSONObject;
import com.liferay.portal.kernel.log.Log;
import com.liferay.portal.kernel.log.LogFactoryUtil;
import com.liferay.portal.kernel.portlet.bridges.mvc.MVCResourceCommand;
import com.liferay.portal.kernel.service.ClassNameLocalServiceUtil;
import com.liferay.portal.kernel.theme.ThemeDisplay;
import com.liferay.portal.kernel.util.ParamUtil;
import com.liferay.portal.kernel.util.Validator;
import com.liferay.portal.kernel.util.WebKeys;

import java.io.PrintWriter;
import java.util.Enumeration;
import java.util.List;

import javax.portlet.PortletException;
import javax.portlet.ResourceRequest;
import javax.portlet.ResourceResponse;

import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;
@Component(
	    property = {
	        "javax.portlet.name=" + LiferayBulkTemplateExportPortletKeys.LIFERAYBULKTEMPLATEEXPORT, 
	        "mvc.command.name=/templates/fetch"
	    },
	    service = MVCResourceCommand.class
	)
public class FetchTemplatesResourceCommand implements MVCResourceCommand{
	
	private Log _log = LogFactoryUtil.getLog(FetchTemplatesResourceCommand.class);
	@Reference
    private DDMTemplateLocalService ddmTemplateLocalService;


	@Override
	public boolean serveResource(ResourceRequest resourceRequest, ResourceResponse resourceResponse)
			throws PortletException {
		ThemeDisplay themeDisplay = (ThemeDisplay) resourceRequest.getAttribute(WebKeys.THEME_DISPLAY);
		try {
            long groupId = ParamUtil.getLong(resourceRequest, "groupId");
            String templateType = ParamUtil.getString(resourceRequest, "templateType");
            
            
            _log.info("Template Type: "+templateType.toString());

            String classNameFull = mapTemplateTypeToClassName(templateType);
            long classNameId = 0;
            if (!Validator.isNull(classNameFull)) {
                classNameId = ClassNameLocalServiceUtil.getClassNameId(classNameFull);
                _log.info("Class Name Id: "+classNameId);
            }

            JSONArray arr = JSONFactoryUtil.createJSONArray();

            // Get all templates in group and filter by classNameId where possible
            List<DDMTemplate> templates = ddmTemplateLocalService.getTemplates(groupId);
            
            for (DDMTemplate t : templates) {
            	_log.info("Templates Classs Name Id: " +t.getClassNameId());
                if (classNameId != 0 && t.getClassNameId() != classNameId) {
                	_log.info("Inside if");
                    continue;
                }
                JSONObject jo = JSONFactoryUtil.createJSONObject();
                jo.put("name", t.getName(themeDisplay.getLocale())); // localized?
                jo.put("templateId", t.getTemplateId());
                jo.put("templateKey", t.getTemplateKey());
                jo.put("externalReferenceCode", t.getExternalReferenceCode());
                jo.put("classNameFull", ClassNameLocalServiceUtil.getClassName(t.getClassNameId()));
                jo.put("structureId", t.getClassPK()); // for DDMStructure templates classPK is structureId
                arr.put(jo);
            }

            JSONObject root = JSONFactoryUtil.createJSONObject();
            root.put("templates", arr);

            resourceResponse.setContentType("application/json");
            PrintWriter pw = resourceResponse.getWriter();
            pw.write(root.toString());
            pw.flush();
        } catch (Exception e) {
            try {
                resourceResponse.getWriter().write("{\"error\":\"" + e.getMessage() + "\"}");
            } catch (Exception ignored) {}
        }
        return true;
    }

    private String mapTemplateTypeToClassName(String templateType) {
        if ("asset-publisher".equals(templateType)) {
        	_log.info("Asset pubisher selected");
            return "com.liferay.asset.kernel.model.AssetEntry";
        } else if ("search-result".equals(templateType)) {
        	_log.info("search result selected");
            return "com.liferay.portal.search.web.internal.result.display.context.SearchResultSummaryDisplayContext";
        } else if ("category-facet".equals(templateType)) {
        	_log.info("category facet selected");
            return "com.liferay.portal.search.web.internal.category.facet.portlet.CategoryFacetPortlet";
        } else if ("web-content".equals(templateType)) {
        	_log.info("web content selected");
            return "com.liferay.dynamic.data.mapping.model.DDMStructure";
        }
        return null;
    }
	}



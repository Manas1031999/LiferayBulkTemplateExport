package com.liferay.bulk.template.exporter.action;

import com.liferay.bulk.template.exporter.constants.LiferayBulkTemplateExportPortletKeys;
import com.liferay.dynamic.data.mapping.model.DDMTemplate;
import com.liferay.dynamic.data.mapping.service.DDMStructureLocalService;
import com.liferay.dynamic.data.mapping.service.DDMTemplateLocalService;
import com.liferay.portal.kernel.log.Log;
import com.liferay.portal.kernel.log.LogFactoryUtil;
import com.liferay.portal.kernel.portlet.bridges.mvc.MVCResourceCommand;
import com.liferay.portal.kernel.service.ClassNameLocalServiceUtil;
import com.liferay.portal.kernel.theme.ThemeDisplay;
import com.liferay.portal.kernel.util.ParamUtil;
import com.liferay.portal.kernel.util.PortalUtil;
import com.liferay.portal.kernel.util.StringUtil;
import com.liferay.portal.kernel.util.Validator;
import com.liferay.portal.kernel.util.WebKeys;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import javax.portlet.PortletException;
import javax.portlet.ResourceRequest;
import javax.portlet.ResourceResponse;

import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

@Component(property = { "javax.portlet.name=" + LiferayBulkTemplateExportPortletKeys.LIFERAYBULKTEMPLATEEXPORT,																											
		"mvc.command.name=/templates/export" }, service = MVCResourceCommand.class)
public class ExportTemplatesResourceCommand implements MVCResourceCommand {
	
	private Log _log = LogFactoryUtil.getLog(ExportTemplatesResourceCommand.class);
	
	@Reference
	private DDMTemplateLocalService ddmTemplateLocalService;

	@Reference
	private DDMStructureLocalService ddmStructureLocalService;

	@Override
	public boolean serveResource(ResourceRequest resourceRequest, ResourceResponse resourceResponse)
			throws PortletException {
		ThemeDisplay themeDisplay = (ThemeDisplay) resourceRequest.getAttribute(WebKeys.THEME_DISPLAY);
		long groupId = ParamUtil.getLong(resourceRequest, "groupId");
		String templateType = ParamUtil.getString(resourceRequest, "templateType");
		
		_log.info("Template Type: "+templateType);
		String classNameFull = mapTemplateTypeToClassName(templateType);
		long classNameId = 0;
		if (!Validator.isNull(classNameFull)) {
			classNameId = ClassNameLocalServiceUtil.getClassNameId(classNameFull);
		}

		try {
			resourceResponse.setContentType("application/zip");
			String fileName = "templates.zip";
			resourceResponse.setProperty("Content-Disposition", "attachment; filename=\"" + fileName + "\"");

			OutputStream os = resourceResponse.getPortletOutputStream();
			ZipOutputStream zos = new ZipOutputStream(os);

			// 1) Build meta.csv in memory and add to zip
			StringBuilder csv = new StringBuilder();
			csv.append("name,templateId,groupId,structureId,classNameFull,templateKey,externalReferenceCode\n");

			List<DDMTemplate> templates = ddmTemplateLocalService.getTemplates(groupId);
			
			List<DDMTemplate> filteredTemplates = new ArrayList<>();
			
			for (DDMTemplate t : templates) {
				if (classNameId == 0 || t.getClassNameId() == classNameId) {
					filteredTemplates.add(t);
				}
			}
			for (DDMTemplate t : filteredTemplates) {
				String name = t.getName(Locale.getDefault());
				long templateId = t.getTemplateId();
				long tgId = t.getGroupId();
				long structureId = t.getClassPK();
				String cnFull = PortalUtil.getClassName(t.getClassNameId());
				String templateKey = StringUtil.trim(t.getTemplateKey());
				String erc = StringUtil.trim(t.getExternalReferenceCode());

				// sanitize fields to CSV (simple quoting)
				csv.append(quoteCsv(name)).append(",").append(templateId).append(",").append(tgId).append(",")
						.append(structureId).append(",").append(quoteCsv(cnFull)).append(",")
						.append(quoteCsv(templateKey)).append(",").append(quoteCsv(erc)).append("\n");
			}

			// add meta.csv entry
			ZipEntry metaEntry = new ZipEntry("meta.csv");
			zos.putNextEntry(metaEntry);
			byte[] metaBytes = csv.toString().getBytes(StandardCharsets.UTF_8);
			zos.write(metaBytes);
			zos.closeEntry();

			// 2) Add each template script as .ftl (use templateKey.ftl or templateId.ftl)
			for (DDMTemplate t : filteredTemplates) {
				/*if (classNameId != 0 && t.getClassNameId() != classNameId) {
					continue;
				}*/
				String script = t.getScript();
				if (script == null)
					script = "";

				String fileBase = null;
				if (!Validator.isNull(t.getTemplateKey())) {
					fileBase = String.valueOf(t.getName(themeDisplay.getLocale()));
				} else if (t.getTemplateId() > 0) {
					fileBase = String.valueOf(t.getName(themeDisplay.getLocale()));
				} else {
					fileBase = t.getName(Locale.getDefault());
				}

				// ensure .ftl extension
				String fileNameEntry = fileBase.endsWith(".ftl") ? fileBase : (fileBase + ".ftl");

				// Normalise filename to avoid path traversal
				fileNameEntry = fileNameEntry.replaceAll("[\\\\/]+", "_");

				ZipEntry te = new ZipEntry(fileNameEntry);
				zos.putNextEntry(te);
				byte[] scriptBytes = script.getBytes(StandardCharsets.UTF_8);
				zos.write(scriptBytes);
				zos.closeEntry();
			}

			zos.finish();
			zos.close();
			os.flush();
		} catch (Exception e) {
			try {
				resourceResponse.getWriter().write("Error creating ZIP: " + e.getMessage());
			} catch (Exception ignored) {
			}
		}

		return true;
	}

	private static String quoteCsv(String s) {
		if (s == null)
			return "";
		String escaped = s.replace("\"", "\"\"");
		return "\"" + escaped + "\"";
	}

	private String mapTemplateTypeToClassName(String templateType) {
		if ("asset-publisher".equals(templateType)) {
			return "com.liferay.asset.kernel.model.AssetEntry";
		} else if ("search-result".equals(templateType)) {
			return "com.liferay.portal.search.web.internal.result.display.context.SearchResultSummaryDisplayContext";
		} else if ("category-facet".equals(templateType)) {
			return "com.liferay.portal.search.web.internal.category.facet.portlet.CategoryFacetPortlet";
		} else if ("web-content".equals(templateType)) {
			return "com.liferay.dynamic.data.mapping.model.DDMStructure";
		}
		return null;
	}
}

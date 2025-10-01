<%@ include file="init.jsp" %>
<%@ page import="com.liferay.portal.kernel.util.Validator" %>

<portlet:defineObjects />

<%
	String currentSiteLabel = "Current site (" + themeDisplay.getScopeGroupId() + ")";
	// prepare resource URLs
    javax.portlet.ResourceURL fetchUrl = renderResponse.createResourceURL();
    fetchUrl.setResourceID("/templates/fetch");

    javax.portlet.ResourceURL exportUrl = renderResponse.createResourceURL();
    exportUrl.setResourceID("/templates/export");
%>

<div class="container-fluid">
    <h3>List & Export Templates</h3>

    <aui:form name="listForm" id="<portlet:namespace/>listForm">
        <aui:row>
            <aui:col width="6">
                <aui:select name="groupId" label="Group (site) ID" id="<portlet:namespace/>groupId">
                    <aui:option value="<%= themeDisplay.getScopeGroupId() %>" label="<%= currentSiteLabel %>" />
                   
                </aui:select>
            </aui:col>

            <aui:col width="6">
                <aui:select name="templateType" label="Template Type" id="<portlet:namespace/>templateType">
                    <aui:option value="asset-publisher" label="Asset Publisher" />
                    <aui:option value="search-result" label="Search Result" />
                    <aui:option value="category-facet" label="Category Facet" />
                    <aui:option value="web-content" label="Web Content" />
                </aui:select>
            </aui:col>
        </aui:row>

        <aui:row>
            <aui:col width="12">
                <aui:button value="List Templates" onClick="fetchTemplates();" cssClass="btn btn-primary" />
            </aui:col>
        </aui:row>
    </aui:form>

    <hr/>

    <div id="<portlet:namespace/>results">
        <p>No templates listed yet.</p>
    </div>

    <div style="margin-top:12px;">
        <button id="<portlet:namespace/>exportBtn" class="btn btn-success" disabled>Export meta.csv + templates.zip</button>
    </div>
</div>

<script>
(function () {
    var ns = '<portlet:namespace />';
    var fetchUrl = '<%= fetchUrl.toString() %>';
    var exportUrl = '<%= exportUrl.toString() %>';

    function getEl(nameSuffix, idFallback) {
        var els = document.getElementsByName(ns + nameSuffix);
        if (els && els.length) return els[0];
        els = document.getElementsByName(nameSuffix);
        if (els && els.length) return els[0];
        if (idFallback) {
            var e = document.getElementById(idFallback);
            if (e) return e;
        }
        return document.getElementById(ns + nameSuffix);
    }

    function getResultsContainer() {
        return document.getElementById(ns + 'results') || document.getElementById('results');
    }
    function getExportBtn() {
        return document.getElementById(ns + 'exportBtn');
    }

    function fetchTemplates() {
        var groupEl = getEl('groupId', ns + 'groupId');
        var typeEl = getEl('templateType', ns + 'templateType');

        if (!groupEl || !typeEl) {
            alert('Group or Template Type not found!');
            return;
        }

        var groupId = groupEl.value;
        var templateType = typeEl.value;

        console.log("Sending => groupId:", groupId, " templateType:", templateType);

        var results = getResultsContainer();
        if (results) results.innerHTML = "<p>Loading…</p>";

        var xhr = new XMLHttpRequest();
        xhr.open('POST', fetchUrl, true);
        xhr.setRequestHeader('Content-Type', 'application/x-www-form-urlencoded; charset=UTF-8');
        xhr.onreadystatechange = function () {
            if (xhr.readyState !== 4) return;
            if (xhr.status === 200) {
                try {
                    var json = JSON.parse(xhr.responseText);
                    renderTemplateList(json);
                } catch (e) {
                    results.innerHTML = '<pre>Invalid JSON: ' + xhr.responseText + '</pre>';
                }
            } else {
                results.innerHTML = '<pre>Server error: ' + xhr.status + '</pre>';
            }
        };

        // 👇 both raw + namespaced key send korchi (safest)
        var body = 'groupId=' + encodeURIComponent(groupId)
                 + '&templateType=' + encodeURIComponent(templateType)
                 + '&' + encodeURIComponent(ns + 'templateType') + '=' + encodeURIComponent(templateType);

        xhr.send(body);
    }

    function renderTemplateList(json) {
        var exportBtn = getExportBtn();

        if (!json || !json.templates || json.templates.length === 0) {
            getResultsContainer().innerHTML = '<p>No templates found.</p>';
            if (exportBtn) exportBtn.disabled = true;
            return;
        }

        var html = '<table class="table table-striped table-bordered"><thead><tr>'
                 + '<th>#</th><th>Name</th><th>TemplateId</th><th>TemplateKey</th>'
                 + '<th>ERC</th><th>ClassName</th><th>StructureId</th>'
                 + '</tr></thead><tbody>';

        json.templates.forEach(function (t, i) {
            html += '<tr>'
                 + '<td>' + (i+1) + '</td>'
                 + '<td>' + escapeHtml(t.name) + '</td>'
                 + '<td>' + (t.templateId || '') + '</td>'
                 + '<td>' + (t.templateKey || '') + '</td>'
                 + '<td>' + (t.externalReferenceCode || '') + '</td>'
                 + '<td>' + (t.classNameFull || '') + '</td>'
                 + '<td>' + (t.structureId || '') + '</td>'
                 + '</tr>';
        });

        html += '</tbody></table>';
        getResultsContainer().innerHTML = html;

        if (exportBtn) {
            exportBtn.disabled = false;
            exportBtn.onclick = function () {
                var groupEl = getEl('groupId', ns + 'groupId');
                var typeEl = getEl('templateType', ns + 'templateType');
                console.log("typeEl: ",typeEl);
                var groupId = encodeURIComponent(groupEl.value);
                var templateType = encodeURIComponent(typeEl.value);
                console.log("templateType: ",templateType);

                var link = exportUrl + (exportUrl.indexOf('?') === -1 ? '?' : '&')
                         + 'groupId=' + encodeURIComponent(groupId) + '&templateType=' + encodeURIComponent(templateType) + '&' + encodeURIComponent(ns + 'templateType') + '=' + encodeURIComponent(templateType);
                console.log("Link: ",link);
                window.location = link;
            };
        }
    }

    function escapeHtml(s) {
        if (!s) return '';
        return String(s).replace(/[&<>"'`=\/]/g, function (c) {
            return {'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;','/':'&#x2F;'}[c];
        });
    }

    window.fetchTemplates = fetchTemplates;
})();
</script>
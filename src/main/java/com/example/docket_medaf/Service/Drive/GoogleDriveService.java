package com.example.docket_medaf.Service.Drive;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.google.api.client.http.FileContent;
import com.google.api.services.drive.Drive;
import com.google.api.services.drive.model.File;
import com.google.api.services.drive.model.FileList;

@Service
public class GoogleDriveService {
    private final Drive drive;

    @Value("${gdrive.folder-name:DocketMedaf-Backup}")
    private String rootFolderName;
    @Value("${gdrive.folder-id:}") // Root على Drive
    private String rootFolderId;

    public GoogleDriveService(Drive drive) {
        this.drive = drive;
    }

    /** get-or-create folder by name under a parent */
    public String getOrCreateFolder(String parentId, String name) throws Exception {
        // Fix: Check for null or empty name
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Folder name cannot be null or empty. Received: '" + name + "'");
        }

        // Sanitize the name - remove any invalid characters for Google Drive
        name = name.trim();

        System.out.println("Creating/finding folder: '" + name + "' under parent: " + parentId);

        String q = "mimeType = 'application/vnd.google-apps.folder' and name = '" + name.replace("'", "\\'")
                + "' and trashed = false";
        if (parentId != null && !parentId.isBlank())
            q += " and '" + parentId + "' in parents";

        System.out.println("Drive query: " + q);

        FileList list = drive.files().list()
                .setQ(q)
                .setFields("files(id,name)")
                .execute();

        if (!list.getFiles().isEmpty()) {
            String folderId = list.getFiles().get(0).getId();
            System.out.println("Found existing folder '" + name + "' with ID: " + folderId);
            return folderId;
        }

        System.out.println("Creating new folder: " + name);
        File meta = new File()
                .setName(name)
                .setMimeType("application/vnd.google-apps.folder");
        if (parentId != null && !parentId.isBlank())
            meta.setParents(List.of(parentId));

        String newFolderId = drive.files().create(meta)
                .setFields("id")
                .execute()
                .getId();

        System.out.println("Created new folder '" + name + "' with ID: " + newFolderId);
        return newFolderId;
    }

    /** upload java.io.File إلى Drive داخل parent معيّن */
    public File upload(java.io.File localFile, String parentId) throws Exception {
        // Fix: Check for null file
        if (localFile == null || !localFile.exists()) {
            throw new IllegalArgumentException("Local file cannot be null or must exist");
        }

        System.out.println("Uploading file: " + localFile.getName() + " to parent: " + parentId);

        File meta = new File().setName(localFile.getName());
        if (parentId != null && !parentId.isBlank())
            meta.setParents(List.of(parentId));

        String mime = java.nio.file.Files.probeContentType(localFile.toPath());
        FileContent media = new FileContent(mime != null ? mime : "application/octet-stream", localFile);

        File uploadedFile = drive.files().create(meta, media)
                .setFields("id,name,webViewLink,parents")
                .execute();

        System.out.println("Upload successful. File ID: " + uploadedFile.getId());
        return uploadedFile;
    }

    public String getRootFolderIdOrThrow() throws Exception {
        System.out.println("Getting root folder ID...");
        System.out.println("rootFolderId from config: '" + rootFolderId + "'");
        System.out.println("rootFolderName from config: '" + rootFolderName + "'");

        // If we have a specific folder ID configured, use it directly
        if (rootFolderId != null && !rootFolderId.trim().isEmpty()) {
            System.out.println("Using configured root folder ID: " + rootFolderId);
            return rootFolderId.trim();
        }

        // Otherwise, create/find folder by name
        if (rootFolderName == null || rootFolderName.trim().isEmpty()) {
            // Fallback to default name if somehow the property is not set
            rootFolderName = "DocketMedaf-Backup";
            System.out.println("Using fallback root folder name: " + rootFolderName);
        }

        System.out.println("No folder ID configured, creating/finding folder by name: " + rootFolderName);
        String created = getOrCreateFolder(null, rootFolderName);
        System.out.println("Root folder '" + rootFolderName + "' resolved to ID: " + created);
        return created;
    }
}
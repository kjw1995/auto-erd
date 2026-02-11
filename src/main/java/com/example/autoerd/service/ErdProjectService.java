package com.example.autoerd.service;

import com.example.autoerd.dto.ErdProject;
import com.example.autoerd.dto.ErdResult;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class ErdProjectService {

    private final Map<String, ErdProject> projects = new ConcurrentHashMap<>();

    public ErdProject save(String name, String sourceType, ErdResult erdResult, boolean compact) {
        String id = UUID.randomUUID().toString().substring(0, 8);
        ErdProject project = ErdProject.builder()
                .id(id)
                .name(name)
                .sourceType(sourceType)
                .createdAt(LocalDateTime.now())
                .erdResult(erdResult)
                .compact(compact)
                .build();
        projects.put(id, project);
        return project;
    }

    public List<ErdProject> findAll() {
        List<ErdProject> list = new ArrayList<>(projects.values());
        list.sort(Comparator.comparing(ErdProject::getCreatedAt).reversed());
        return list;
    }

    public ErdProject findById(String id) {
        ErdProject project = projects.get(id);
        if (project == null) {
            throw new RuntimeException("프로젝트를 찾을 수 없습니다: " + id);
        }
        return project;
    }

    public void delete(String id) {
        if (projects.remove(id) == null) {
            throw new RuntimeException("프로젝트를 찾을 수 없습니다: " + id);
        }
    }
}

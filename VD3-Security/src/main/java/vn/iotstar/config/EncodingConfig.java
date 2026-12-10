package vn.iotstar.config;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.multipart.support.MultipartFilter;

@Configuration
public class EncodingConfig {
    @Bean
    FilterRegistrationBean<MultipartFilter> multipartFilter() {
        var multipart = new MultipartFilter();
        multipart.setMultipartResolverBeanName("multipartResolver");
        var registration = new FilterRegistrationBean<>(multipart);
        registration.addUrlPatterns("/products/*");
        registration.setOrder(-101);
        return registration;
    }
}

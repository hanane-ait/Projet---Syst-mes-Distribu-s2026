package org.example.customerservice.service;

import org.example.customerservice.entities.Customer;
import org.example.customerservice.repository.CustomerRepository;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Service;

import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
@Service
public class CustomerService {
    private CustomerRepository customerRepository;
    public CustomerService(CustomerRepository customerRepository){
        this.customerRepository=customerRepository;
    }
    @PreAuthorize("hasRole('CONSEILLER')")
    @McpTool(description = "Get all customers")
    public List<Customer> getAllCustomers() {
        return customerRepository.findAll();
    }

    @PreAuthorize("hasRole('CONSEILLER')")
    @McpTool(description = "find customer by id")
    public Customer findCustomerById(
            @McpToolParam(description = "The customer id") Long id) {

        return customerRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Customer Not found"));
    }

    @PreAuthorize("hasRole('CONSEILLER')")
    @McpTool(description = "save new customer")
    public Customer saveCustomer(
            @McpToolParam(description = "The customer to save (name,email)")
            Customer customer) {

        return customerRepository.save(customer);
    }
}
